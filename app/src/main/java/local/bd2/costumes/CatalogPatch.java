package local.bd2.costumes;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

final class CatalogPatch {
    static final class Edit {
        final int offset;
        final byte[] original;
        final byte[] swapped;
        final int inlet;
        final byte[][] alternatives;

        Edit(JSONArray row) throws JSONException {
            offset = row.getInt(0);
            original = row.getString(1).getBytes(StandardCharsets.US_ASCII);
            swapped = row.getString(2).getBytes(StandardCharsets.US_ASCII);
            inlet = row.length() > 3 ? row.getInt(3) : -1;
            if (inlet >= 0) {
                JSONArray options = row.getJSONArray(4);
                alternatives = new byte[options.length()][];
                for (int i = 0; i < alternatives.length; i++) alternatives[i] = options.getString(i).getBytes(StandardCharsets.US_ASCII);
            } else alternatives = null;
        }

        boolean matches(byte[] catalog, byte[] expected) {
            for (int i = 0; i < expected.length; i++) {
                if (catalog[offset + i] != expected[i]) return false;
            }
            return true;
        }

        int choice(byte[] catalog) {
            for (int i = 0; i < alternatives.length; i++) if (matches(catalog, alternatives[i])) return i;
            return -1;
        }
    }

    static final class CgInlet {
        final String label;
        final int options, defaultChoice;
        final int[] stages;

        CgInlet(JSONObject row) throws JSONException {
            label = row.getString("label");
            options = row.getInt("options");
            defaultChoice = row.getInt("default");
            JSONArray available = row.optJSONArray("stages");
            stages = new int[options];
            for (int i = 0; i < options; i++) stages[i] = available == null ? i + 1 : available.getInt(i);
        }
    }

    static final class Group {
        final String id, category, character, base, costume;
        final String aliases;
        final List<Edit> edits = new ArrayList<>();
        final List<CgInlet> inlets = new ArrayList<>();

        Group(JSONObject row) throws JSONException {
            id = row.getString("id");
            category = row.optString("category");
            character = row.optString("character");
            base = row.optString("base");
            costume = row.optString("costume");
            JSONArray names = row.optJSONArray("aliases");
            List<String> values = new ArrayList<>();
            if (names != null) for (int i = 0; i < names.length(); i++) values.add(names.getString(i));
            aliases = String.join(" ", values);
            JSONArray changes = row.getJSONArray("changes");
            for (int i = 0; i < changes.length(); i++) edits.add(new Edit(changes.getJSONArray(i)));
            JSONArray cg = row.optJSONArray("cg");
            if (cg != null) for (int i = 0; i < cg.length(); i++) inlets.add(new CgInlet(cg.getJSONObject(i)));
        }
    }

    final List<Group> groups = new ArrayList<>();
    private final String stockHash;
    final int size;

    CatalogPatch(String text) throws JSONException {
        JSONObject json = new JSONObject(text);
        stockHash = json.getString("stockHash");
        size = json.getInt("size");
        JSONArray list = json.getJSONArray("groups");
        for (int i = 0; i < list.length(); i++) groups.add(new Group(list.getJSONObject(i)));
    }

    boolean[] inspect(byte[] catalog) throws IOException {
        if (catalog.length != size) throw new IOException("游戏资源索引大小不匹配，请使用与补丁对应的资源版本。");
        List<Edit> edits = new ArrayList<>();
        boolean[] installed = new boolean[groups.size()];
        for (int i = 0; i < groups.size(); i++) {
            boolean hasOriginal = false;
            boolean hasSwapped = false;
            Group group = groups.get(i);
            int[] choices = new int[group.inlets.size()];
            java.util.Arrays.fill(choices, -1);
            for (Edit edit : group.edits) {
                if (edit.matches(catalog, edit.original)) hasOriginal = true;
                else if (edit.inlet >= 0) {
                    int picked = edit.choice(catalog);
                    if (picked < 0 || (choices[edit.inlet] >= 0 && choices[edit.inlet] != picked)) throw unsupported();
                    choices[edit.inlet] = picked;
                    hasSwapped = true;
                } else if (edit.matches(catalog, edit.swapped)) hasSwapped = true;
                else throw unsupported();
                edits.add(edit);
            }
            if (hasOriginal && hasSwapped) throw unsupported();
            installed[i] = hasSwapped;
        }
        edits.sort((a, b) -> Integer.compare(a.offset, b.offset));
        MessageDigest normal = digest();
        int offset = 0;
        for (Edit edit : edits) {
            normal.update(catalog, offset, edit.offset - offset);
            normal.update(edit.original);
            offset = edit.offset + edit.original.length;
        }
        normal.update(catalog, offset, catalog.length - offset);
        if (!hex(normal.digest()).equals(stockHash)) throw unsupported();
        return installed;
    }

    void setGroup(byte[] catalog, int index, boolean swap) {
        setGroup(catalog, index, swap, null);
    }

    void setGroup(byte[] catalog, int index, boolean swap, int[] choices) {
        for (Edit edit : groups.get(index).edits) {
            byte[] desired = edit.original;
            if (swap) desired = choices != null && edit.inlet >= 0 ? edit.alternatives[choices[edit.inlet]] : edit.swapped;
            System.arraycopy(desired, 0, catalog, edit.offset, desired.length);
        }
    }

    int[] cgChoices(byte[] catalog, int index) {
        Group group = groups.get(index);
        int[] choices = new int[group.inlets.size()];
        for (int i = 0; i < choices.length; i++) choices[i] = group.inlets.get(i).defaultChoice;
        for (Edit edit : group.edits) {
            if (edit.inlet >= 0) {
                int current = edit.choice(catalog);
                if (current >= 0) choices[edit.inlet] = current;
            }
        }
        return choices;
    }

    static MessageDigest digest() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException error) { throw new IllegalStateException(error); }
    }

    static String hash(byte[] bytes) { return hex(digest().digest(bytes)); }

    private static String hex(byte[] bytes) {
        char[] alphabet = "0123456789abcdef".toCharArray();
        StringBuilder result = new StringBuilder(2 * bytes.length);
        for (byte value : bytes) {
            result.append(alphabet[(value >> 4) & 15]);
            result.append(alphabet[value & 15]);
        }
        return result.toString();
    }

    private static IOException unsupported() {
        return new IOException("资源索引版本不匹配，或含有其他方式改过的条目。没有写入文件。");
    }
}
