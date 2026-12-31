package local.bd2.costumes;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONObject;

/** Verify the visible order while keeping the original catalog indices for every control. */
public final class VerifyCostumeOrder {
    public static void main(String[] args) throws Exception {
        Path assets = Path.of("app/src/main/assets");
        CatalogPatch patch = new CatalogPatch(Files.readString(assets.resolve("groups.json")));
        JSONObject en = new JSONObject(Files.readString(assets.resolve("labels-en.json"))).getJSONObject("groups");
        for (boolean english : new boolean[]{false, true}) {
            List<CostumeLabel> labels = new ArrayList<>();
            for (CatalogPatch.Group group : patch.groups)
                labels.add(new CostumeLabel(labels.size(), group, english ? en : null));
            List<CostumeLabel> original = new ArrayList<>(labels);
            CostumeLabel.sortForDisplay(labels, english);
            for (String category : List.of("skin", "skill", "lobby")) {
                List<String> ids = new ArrayList<>();
                List<String> names = new ArrayList<>();
                Set<String> seen = new HashSet<>();
                String previous = null;
                for (CostumeLabel label : labels) {
                    if (original.get(label.index) != label) throw new AssertionError("Index changed");
                    CatalogPatch.Group group = patch.groups.get(label.index);
                    if (!category.equals(group.category)) continue;
                    if (!label.character.equals(previous) && !seen.add(label.character))
                        throw new AssertionError("Split character: " + label.character);
                    previous = label.character;
                    names.add(label.character);
                    ids.add(group.id);
                }
                int lucky = ids.indexOf("003392"), wistful = ids.indexOf("003393");
                if (lucky < 0 || wistful < 0 || wistful - lucky != (english ? 1 : -1))
                    throw new AssertionError(category + " Nebris order: " + ids);
                if (english && !names.equals(names.stream().sorted(String.CASE_INSENSITIVE_ORDER).toList()))
                    throw new AssertionError(names);
                if (!english && !(names.indexOf("奥利维耶") < names.indexOf("布莱德")
                        && names.indexOf("布莱德") < lucky && lucky < names.indexOf("尤里")))
                    throw new AssertionError(names);
                System.out.println(category + " " + ids.size() + " " + String.join(",", ids));
            }
        }
    }
}
