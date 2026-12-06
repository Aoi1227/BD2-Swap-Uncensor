package local.bd2.costumes;

import org.json.JSONException;
import org.json.JSONObject;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

final class SkinVariant {
    final String label, path, before, after, apply, restore, officialMd5;
    final Map<String, String> previous = new HashMap<>();
    final boolean pristine;

    SkinVariant(JSONObject item) throws JSONException {
        label = item.getString("label");
        path = item.getString("path");
        before = item.getString("before");
        after = item.getString("after");
        apply = item.getString("apply");
        restore = item.getString("restore");
        officialMd5 = item.optString("officialMd5");
        JSONObject old = item.getJSONObject("previous");
        for (Iterator<String> hashes = old.keys(); hashes.hasNext();) {
            String hash = hashes.next();
            previous.put(hash, old.getString(hash));
        }
        pristine = item.getBoolean("pristine");
    }

    String display() { return label + (label.startsWith("斐杰·圣诞") ? "  · 游戏内暂未出" : "")
            + (!pristine ? "  · 需此前底包" : ""); }
}
