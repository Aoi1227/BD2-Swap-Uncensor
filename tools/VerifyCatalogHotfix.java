package local.bd2.costumes;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Offline regression check. Supply pristine catalogs only. No game files are written. */
public final class VerifyCatalogHotfix {
    private static CatalogPatch load(String name) throws Exception {
        return new CatalogPatch(Files.readString(Path.of("app/src/main/assets/" + name + ".json")));
    }

    private static void check(boolean value) {
        if (!value) throw new AssertionError();
    }

    private static void reject(CatalogMigration migration, byte[] data) {
        try {
            migration.inspect(data);
            throw new AssertionError("Accepted an incompatible catalog");
        } catch (IOException expected) { }
    }

    public static void main(String[] args) throws Exception {
        CatalogPatch patch = load("groups");
        CatalogMigration migration = new CatalogMigration(patch, patch, load("groups-2.2.2"), load("groups-2.0.15"),
                load("groups-2.0.13"), load("groups-2.0.2"), load("legacy-groups"));
        List<CatalogPatch.Edit> edits = new ArrayList<>();
        for (CatalogPatch.Group group : patch.groups) edits.addAll(group.edits);
        for (String file : args) {
            byte[] data = Files.readAllBytes(Path.of(file));
            String before = CatalogPatch.hash(data);
            CatalogMigration.State state = migration.inspect(data);
            for (boolean active : state.active) check(!active);
            CatalogPatch rules = state.target;
            if (rules == patch) System.out.println("Layout " + CatalogLayout.fingerprint(data, edits));
            int options = 0;
            for (int i = 0; i < rules.groups.size(); i++) {
                CatalogPatch.Group group = rules.groups.get(i);
                int[] picks = group.inlets.stream().mapToInt(x -> x.defaultChoice).toArray();
                rules.setGroup(data, i, true, picks);
                for (int j = 0; j < picks.length; j++) {
                    for (int k = 0; k < group.inlets.get(j).options; k++) {
                        picks[j] = k;
                        rules.setGroup(data, i, true, picks);
                        check(Arrays.equals(picks, rules.cgChoices(data, i)));
                        options++;
                    }
                }
                CatalogMigration.State changed = migration.inspect(data);
                for (int j = 0; j < changed.active.length; j++) check(changed.active[j] == (i == j));
                check(changed.restore(data) == 1 && before.equals(CatalogPatch.hash(data)));
            }
            for (int i = 0; i < rules.groups.size(); i++) rules.setGroup(data, i, true);
            check(migration.inspect(data).restore(data) == rules.groups.size());
            check(before.equals(CatalogPatch.hash(data)));
            CatalogPatch.Edit first = rules.groups.get(0).edits.get(0);
            System.arraycopy(first.swapped, 0, data, first.offset, first.swapped.length);
            reject(migration, data);
            System.arraycopy(first.original, 0, data, first.offset, first.original.length);
            for (int at : new int[]{0, first.offset, first.offset - 100, data.length - 1}) {
                data[at] ^= 1;
                reject(migration, data);
                data[at] ^= 1;
            }
            check(before.equals(CatalogPatch.hash(data)));
            System.out.println("Passed " + rules.groups.size() + " groups, " + options + " CG options, " + before);
        }
    }
}
