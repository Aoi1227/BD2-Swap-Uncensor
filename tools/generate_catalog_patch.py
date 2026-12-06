"""Generate reversible index patches from a local, pristine Android Addressables catalog."""

import argparse
import base64
from collections import defaultdict
from hashlib import sha256
import json
from pathlib import Path
import re
import struct


ENTRY = struct.Struct("<7i")
SKIN = re.compile(r"((?:illust_(?:(?:inven|simple|skill)_)?char|icon_(?:char|costume))#)(?:_\d+)?(\.png|\.prefab)")
SKILL = re.compile(r"(?:cutscene(?:_char#_set|#)(?:_v[23])?\.prefab|char#(?:_skill)?(?:_v[23])?\.playable)")
LOOP = re.compile(r"cutscene#_loop(?:_(\d+))?(_v[23])?\.prefab")
COVER = re.compile(r"illust_loop_char#_(\d+)\.png")


def addresses(names, costume):
    result = {}
    for name in names:
        if costume not in name:
            continue
        key = name.replace(costume, "#")
        match = SKIN.fullmatch(key)
        if match:
            key = "".join(match.groups())
        elif not any(pattern.fullmatch(key) for pattern in (SKILL, LOOP, COVER)):
            continue
        if key in result:
            raise ValueError(f"Ambiguous address {costume} {key}")
        result[key] = name
    return result


def loop_key(slot, version=""):
    return "cutscene#_loop" + (f"_{slot}" if slot != 1 else "") + version + ".prefab"


def lookup(keys, template):
    unversioned = re.sub(r"_v[23](?=\.)", "", template)
    return next((keys[key] for key in (template, unversioned) if key in keys), None)


def encode_row(raw, index, replacements):
    offset = 4 + ENTRY.size * index
    # Base64 chunks may include adjacent bytes, but never adjacent modified fields.
    begin, end = offset // 3 * 3, (offset + 22) // 3 * 3
    stock = raw[begin:end]
    options = []
    for target in replacements:
        scratch = bytearray(stock)
        struct.pack_into("<5i", scratch, offset - begin, *target[:5])
        options.append(base64.b64encode(scratch).decode("ascii"))
    return begin // 3 * 4, base64.b64encode(stock).decode("ascii"), options


def build(catalog, pairs):
    fields = json.loads(catalog)
    names = fields["m_InternalIds"]
    types = fields["m_resourceTypes"]
    blob = fields["m_EntryDataString"].encode("ascii")
    raw = base64.b64decode(blob, validate=True)
    entries = list(ENTRY.iter_unpack(raw[4:]))
    if len(entries) != struct.unpack_from("<i", raw)[0] or catalog.count(blob) != 1:
        raise ValueError("Unexpected entry layout")
    start = catalog.index(blob)
    by_name = defaultdict(list)
    for index, entry in enumerate(entries):
        by_name[names[entry[0]].lower()].append(index)

    def resolve(name, source):
        matches = [entries[i] for i in by_name.get(name, ()) if
                   (entries[i][1], entries[i][6]) == (source[1], source[6])]
        if len(matches) > 1:
            matches = [entry for entry in matches if entry[2] == source[2]]
        if len(matches) > 1:
            raise ValueError(f"Ambiguous target {name}")
        return matches[0] if matches and matches[0][2] >= 0 else None

    groups, report = [], []
    touched = set()
    for character, base_id, base, style_id, style, *aliases in pairs:
        sections = {category: [] for category in ("skin", "skill", "lobby")}
        missing = {category: [] for category in sections}
        inlets = []
        for source_id, source_title, target_id, target_title in (
                (base_id, base, style_id, style), (style_id, style, base_id, base)):
            source_keys = addresses(by_name, source_id)
            target_keys = addresses(by_name, target_id)
            slots = sorted(int(match[1] or 1) for key in target_keys
                           if (match := LOOP.fullmatch(key)) and not match[2])
            selected = {}
            for template, source_name in source_keys.items():
                match = LOOP.fullmatch(template) or COVER.fullmatch(template)
                category = "lobby" if match else ("skin" if SKIN.fullmatch(template) else "skill")
                for index in by_name[source_name]:
                    entry = entries[index]
                    if template.endswith(".playable") and types[entry[6]]["m_ClassName"] != "UnityEngine.Timeline.TimelineAsset":
                        continue
                    if match:
                        slot = int(match[1] or 1)
                        def target_name(choice):
                            if COVER.fullmatch(template):
                                return target_keys.get(f"illust_loop_char#_{choice}.png")
                            return lookup(target_keys, loop_key(choice, match[2] or ""))
                        alternatives = [resolve(target_name(choice), entry) for choice in slots]
                        if slot not in selected:
                            selected[slot] = []
                        selected[slot].append((index, source_name, alternatives))
                        continue
                    target = resolve(lookup(target_keys, template), entry)
                    if target is None:
                        missing[category].append(source_name)
                        continue
                    offset, stock, options = encode_row(raw, index, [target])
                    sections[category].append([start + offset, stock, options[0]])
            for slot, records in selected.items():
                choices = [i for i in range(len(slots)) if all(row[2][i] is not None for row in records)]
                if not choices:
                    missing["lobby"].extend(row[1] for row in records)
                    continue
                default = next((pos for pos, choice in enumerate(choices) if slots[choice] == slot), 0)
                selector = len(inlets)
                if len(choices) > 1:
                    inlets.append({"label": f"{source_title} · 入口 {slot} → {target_title}",
                                   "options": len(choices), "default": default,
                                   "stages": [slots[choice] for choice in choices]})
                for index, _, targets in records:
                    offset, stock, options = encode_row(raw, index, [targets[i] for i in choices])
                    change = [start + offset, stock, options[default]]
                    if len(choices) > 1:
                        change.extend([selector, options])
                    sections["lobby"].append(change)

        for category, changes in sections.items():
            if not changes:
                continue
            for offset, stock, swapped, *options in changes:
                positions = set(range(offset, offset + len(stock)))
                if stock == swapped or touched.intersection(positions):
                    raise ValueError(f"Ineffective or overlapping edit for {character} at {offset}")
                if options and (len(set(options[1])) != len(options[1]) or stock in options[1]):
                    raise ValueError(f"Ambiguous CG choice for {character} at {offset}")
                touched.update(positions)
            group = dict(id=style_id, label=f"{character}  {base} ↔ {style}", category=category,
                         character=character, base=base, costume=style, aliases=aliases, changes=changes)
            if category == "lobby" and inlets:
                group["cg"] = inlets
            groups.append(group)
        report.append({"character": character, "rows": {key: len(value) for key, value in sections.items()},
                       "missing": {key: sorted(set(value)) for key, value in missing.items() if value},
                       "selectors": len(inlets)})
    return {"stockHash": sha256(catalog).hexdigest(), "size": len(catalog), "groups": groups}, report


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("catalog", type=Path)
    parser.add_argument("output", type=Path)
    parser.add_argument("--report", type=Path)
    args = parser.parse_args()
    pairs = json.loads(Path(__file__).with_name("costumes.json").read_text(encoding="utf-8"))
    patch, report = build(args.catalog.read_bytes(), pairs)
    args.output.write_text(json.dumps(patch, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    if args.report:
        args.report.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"{len(pairs)} costumes, {len(patch['groups'])} independently reversible groups")


if __name__ == "__main__":
    main()
