package local.bd2.costumes;

import java.util.HashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** A manifest may veto a stale cache path. It can never authorize or redirect a write. */
final class BundleVersions {
    static final class Entry {
        final String hash, md5;
        final long size;

        Entry(String hash, String md5, long size) {
            this.hash = hash;
            this.md5 = md5;
            this.size = size;
        }
    }

    private static final Entry UNKNOWN = new Entry("", "", -1);
    private final Map<String, Entry> versions = new HashMap<>();
    final String version;

    BundleVersions() { version = "-"; }

    BundleVersions(String manifest) throws JSONException {
        JSONObject root = new JSONObject(manifest);
        String value = root.optString("version");
        version = value.matches("[0-9]{1,24}(?:[.-][0-9]{1,8}){0,3}") ? value : "-";
        JSONArray rows = root.getJSONArray("bundles");
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            String name = row.getString("bundleName");
            String hash = row.getString("hash");
            Entry prior = versions.get(name);
            if (prior != null && !prior.hash.equals(hash)) versions.put(name, UNKNOWN);
            else versions.put(name, new Entry(hash, row.optString("fileHash"), row.optLong("size", -1)));
        }
    }

    Entry lookup(String path) {
        return versions.getOrDefault(path.substring(0, path.indexOf('/')), UNKNOWN);
    }

    boolean changed(String path) {
        int slash = path.indexOf('/');
        Entry current = versions.get(path.substring(0, slash));
        return current != null && !current.hash.equals(path.substring(slash + 1));
    }
}
