"""Prepare signed offline resource releases. This command never contacts GitHub."""
import argparse
import base64
import ctypes
from ctypes import wintypes as w
import hashlib
import json
import os
from pathlib import Path
import re

from cryptography.hazmat.primitives import hashes, serialization as ser
from cryptography.hazmat.primitives.asymmetric import ec

ROOT = Path(__file__).resolve().parents[1]
PUBLIC = ROOT / "app/src/main/assets/resources-public.der"
MANIFEST = ROOT / "resources/manifest.json"
CHANNEL = "local.bd2.costumes.resources.v1"


class Blob(ctypes.Structure):
    _fields_ = [("length", w.DWORD), ("data", ctypes.c_void_p)]


def protect(data, decrypt=False):
    # Windows DPAPI, current user only. Keys never travel through arguments or stdout.
    buf = ctypes.create_string_buffer(data)
    src, dst = Blob(len(data), ctypes.addressof(buf)), Blob()
    api = ctypes.windll.crypt32
    op = api.CryptUnprotectData if decrypt else api.CryptProtectData
    if not op(ctypes.byref(src), None, None, None, None, 1, ctypes.byref(dst)):
        raise ctypes.WinError()
    try:
        return ctypes.string_at(dst.data, dst.length)
    finally:
        ctypes.windll.kernel32.LocalFree(ctypes.c_void_p(dst.data))


def public_bytes(key):
    return key.public_key().public_bytes(ser.Encoding.DER, ser.PublicFormat.SubjectPublicKeyInfo)


def signing_key(create):
    keyfile = Path(os.environ["LOCALAPPDATA"]) / "BD2Swap" / "resource-signing.dpapi"
    if create:
        if keyfile.exists() or PUBLIC.exists() or MANIFEST.exists():
            raise ValueError("Refusing to replace an existing signing identity or baseline")
        keyfile.parent.mkdir(parents=True, exist_ok=True)
        key = ec.generate_private_key(ec.SECP256R1())
        with keyfile.open("xb") as f:
            f.write(protect(key.private_bytes(ser.Encoding.DER, ser.PrivateFormat.PKCS8, ser.NoEncryption())))
        PUBLIC.write_bytes(public_bytes(key))
    key = ser.load_der_private_key(protect(keyfile.read_bytes(), True), password=None)
    if public_bytes(key) != PUBLIC.read_bytes():
        raise ValueError("Signing key does not match the app's public key")
    return key


def verified(path):
    envelope = json.loads(path.read_bytes())
    raw = base64.b64decode(envelope["payload"], validate=True)
    signature = base64.b64decode(envelope["signature"], validate=True)
    ser.load_der_public_key(PUBLIC.read_bytes()).verify(signature, raw, ec.ECDSA(hashes.SHA256()))
    doc = json.loads(raw)
    if doc["channel"] != CHANNEL:
        raise ValueError("Wrong resource channel")
    return doc


def inputs(base, local):
    files = {n: base / n for n in ("groups.json", "labels-en.json")}
    files["variants.json"] = local / "variants.json"
    for row in json.loads(files["variants.json"].read_bytes()):
        for name in [row["apply"], row["restore"], *row["previous"].values()]:
            if not re.fullmatch(r"[a-zA-Z0-9_-]{1,100}\.gz", name):
                raise ValueError("Invalid patch name")
            files["variants/" + name] = local / "variants" / name
    return files


def build(args):
    initial = args.command == "init"
    key = signing_key(initial)
    if initial:
        revision, previous = 0, {}
        output = MANIFEST.parent
    else:
        old = verified(args.previous)
        revision = args.revision
        if not old["revision"] < revision <= 2147483647 or args.min_code < old["minCode"]:
            raise ValueError("Increment revision and do not lower minCode")
        previous = {row["sha"]: row["source"] for row in old["files"]}
        output = args.out
        if output.exists():
            raise ValueError("Use a new output directory")
    files = inputs(args.base, args.local)
    rows, uploads = [], {}
    for name, path in sorted(files.items()):
        data = path.read_bytes()
        if not 0 < len(data) <= (2_000_000 if name.endswith(".json") else 64_000_000):
            raise ValueError(f"Invalid length for {name}")
        sha = hashlib.sha256(data).hexdigest()
        # Files supplied by the APK must retain their original logical name.
        source = previous.get(sha, revision)
        if source == 0 and not initial and not any(
                f["name"] == name and f["sha"] == sha for f in old["files"]):
            source = revision
        if source == revision and not initial:
            uploads[sha] = path
        rows.append(dict(name=name, size=len(data), sha=sha, source=source))
    if len(rows) > 512 or sum(f["size"] for f in rows) > 256_000_000:
        raise ValueError("Resource limit exceeded")
    if not initial and rows == old["files"]:
        raise ValueError("No resource changes")
    doc = dict(channel=CHANNEL, revision=revision, minCode=args.min_code,
               notes=args.notes, english=args.english, files=rows)
    if max(len(args.notes.encode()), len(args.english.encode())) > 1200:
        raise ValueError("Release notes too long")
    payload = json.dumps(doc, ensure_ascii=False, separators=(",", ":")).encode()
    signature = key.sign(payload, ec.ECDSA(hashes.SHA256()))
    wrapper = {k: base64.b64encode(value).decode() for k, value in
               (("payload", payload), ("signature", signature))}
    output.mkdir(parents=True, exist_ok=initial)
    for sha, path in uploads.items():
        data = path.read_bytes()
        if hashlib.sha256(data).hexdigest() != sha:
            raise ValueError("Inputs changed while preparing the release")
        (output / (sha + ".bin")).write_bytes(data)
    manifest = output / "manifest.json"
    with manifest.open("x", encoding="utf8", newline="\n") as f:
        json.dump(wrapper, f, separators=(",", ":"))
        f.write("\n")
    if verified(manifest) != doc:
        raise ValueError("Signature verification failed")
    print(f"resources-{revision}: {len(rows)} files, {len(uploads)} uploads. Offline only.")


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("command", choices=("init", "prepare"))
    cli.add_argument("--previous", type=Path, default=MANIFEST)
    cli.add_argument("--base", type=Path, default=ROOT / "app/src/main/assets")
    cli.add_argument("--local", type=Path, default=ROOT / "app/local-assets")
    cli.add_argument("--revision", type=int)
    cli.add_argument("--min-code", type=int, default=33)
    cli.add_argument("--out", type=Path)
    cli.add_argument("--notes", default="")
    cli.add_argument("--english", default="")
    a = cli.parse_args()
    if a.command == "prepare" and not (a.revision and a.out and a.notes and a.english):
        cli.error("prepare requires --revision --out --notes --english")
    build(a)
