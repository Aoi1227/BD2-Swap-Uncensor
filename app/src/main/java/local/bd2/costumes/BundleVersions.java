package local.bd2.costumes;

import java.util.HashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** A manifest may veto a stale cache path. It can never authorize or redirect a write. */
final class BundleVersions {
    private final Map<String, String> versions = new HashMap<>();

    BundleVersions() {}

    BundleVersions(String manifest) throws JSONException {
        JSONArray rows = new JSONObject(manifest).getJSONArray("bundles");
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.getJSONObject(i);
            String name = row.getString("bundleName");
            String hash = row.getString("hash");
            String prior = versions.put(name, hash);
            if (prior != null && !prior.equals(hash)) versions.put(name, "");
        }
    }

    boolean changed(String path) {
        int slash = path.indexOf('/');
        String current = versions.get(path.substring(0, slash));
        return current != null && !current.equals(path.substring(slash + 1));
    }
}
