package local.bd2.costumes;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

final class CatalogMigration {
    static final class State {
        final CatalogPatch rules;
        final boolean[] active;

        State(CatalogPatch rules, boolean[] active) {
            this.rules = rules;
            this.active = active;
        }

        int restore(byte[] catalog) {
            int count = 0;
            for (int i = 0; i < active.length; i++) {
                if (active[i]) {
                    rules.setGroup(catalog, i, false);
                    count++;
                }
            }
            return count;
        }
    }

    private final CatalogPatch current, twoWay, legacy;

    CatalogMigration(CatalogPatch current, CatalogPatch twoWay, CatalogPatch legacy) {
        this.current = current;
        this.twoWay = twoWay;
        this.legacy = legacy;
    }

    State inspect(byte[] catalog) throws IOException {
        try { return new State(current, current.inspect(catalog)); }
        catch (IOException mismatch) {
            try { return new State(twoWay, twoWay.inspect(catalog)); }
            catch (IOException notTwoWay) {
                try { return new State(legacy, legacy.inspect(catalog)); }
                catch (IOException notLegacy) { throw mismatch; }
            }
        }
    }

    boolean[] convert(byte[] catalog, State source) throws IOException {
        if (source.rules == current) return source.active;
        Map<String, int[]> active = new HashMap<>();
        for (int i = 0; i < source.active.length; i++) {
            if (!source.active[i]) continue;
            CatalogPatch.Group group = source.rules.groups.get(i);
            String key = group.id + "/" + group.category;
            active.put(key, source.rules == twoWay ? source.rules.cgChoices(catalog, i) : null);
        }
        source.restore(catalog);
        current.inspect(catalog);
        for (int i = 0; i < current.groups.size(); i++) {
            CatalogPatch.Group group = current.groups.get(i);
            String key = group.id + "/" + group.category;
            if (source.rules == legacy && active.containsKey(group.id + "/")) {
                current.setGroup(catalog, i, true);
            } else if (active.containsKey(key)) {
                // The old rules list original-costume entries first, before the removed reverse direction.
                int[] existing = active.get(key);
                current.setGroup(catalog, i, true, Arrays.copyOf(existing, group.inlets.size()));
            }
        }
        return current.inspect(catalog);
    }
}
