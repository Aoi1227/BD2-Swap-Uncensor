package local.bd2.costumes;

import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

final class CatalogMigration {
    static final class State {
        final CatalogPatch rules, target;
        final boolean[] active;

        State(CatalogPatch rules, CatalogPatch target, byte[] catalog) throws IOException {
            this.rules = rules;
            this.target = target;
            this.active = rules.inspect(catalog);
        }

        boolean needsMigration() { return rules != target; }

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

    private final CatalogPatch latest, bundled, december18, beforeHotfix, previous, twoWay, legacy;

    CatalogMigration(CatalogPatch latest, CatalogPatch beforeHotfix, CatalogPatch previous,
                     CatalogPatch twoWay, CatalogPatch legacy) {
        this(latest, latest, beforeHotfix, previous, twoWay, legacy);
    }

    CatalogMigration(CatalogPatch latest, CatalogPatch bundled, CatalogPatch beforeHotfix,
                     CatalogPatch previous, CatalogPatch twoWay, CatalogPatch legacy) {
        this(latest, bundled, bundled, beforeHotfix, previous, twoWay, legacy);
    }

    CatalogMigration(CatalogPatch latest, CatalogPatch bundled, CatalogPatch december18,
                     CatalogPatch beforeHotfix, CatalogPatch previous, CatalogPatch twoWay, CatalogPatch legacy) {
        this.latest = latest;
        this.bundled = bundled;
        this.december18 = december18;
        this.beforeHotfix = beforeHotfix;
        this.previous = previous;
        this.twoWay = twoWay;
        this.legacy = legacy;
    }

    boolean isCatalogSize(long size) {
        return size == latest.size || size == bundled.size || size == december18.size
                || size == beforeHotfix.size || size == previous.size;
    }

    State inspect(byte[] catalog) throws IOException {
        if (latest != bundled && catalog.length == latest.size) {
            try { return new State(latest, latest, catalog); }
            catch (IOException differentCatalog) { /* retain all bundled catalog checks */ }
        }
        if (bundled != december18 && catalog.length == bundled.size) {
            try { return new State(bundled, bundled, catalog); }
            catch (IOException mismatch) {
                if (catalog.length != december18.size && catalog.length != beforeHotfix.size
                        && catalog.length != previous.size) throw mismatch;
            }
        }
        // Migrate only within the same game catalog. Offsets differ between game updates.
        if (catalog.length != previous.size) {
            // Both December 17 catalogs have the same size. Validate the entire normalized hash.
            try { return new State(december18, december18, catalog); }
            catch (IOException mismatch) {
                if (catalog.length != beforeHotfix.size) throw mismatch;
                return new State(beforeHotfix, beforeHotfix, catalog);
            }
        }
        try { return new State(previous, previous, catalog); }
        catch (IOException mismatch) {
            try { return new State(twoWay, previous, catalog); }
            catch (IOException notTwoWay) {
                try { return new State(legacy, previous, catalog); }
                catch (IOException notLegacy) { throw mismatch; }
            }
        }
    }

    boolean[] convert(byte[] catalog, State source) throws IOException {
        if (!source.needsMigration()) return source.active;
        CatalogPatch current = source.target;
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
