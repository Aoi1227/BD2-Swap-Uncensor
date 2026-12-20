package local.bd2.costumes;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/** Only fixed data files can be selected. URLs and local filenames are derived by the app. */
final class ResourceManifest {
    static final int LIMIT = 256_000;
    final int revision, minCode;
    final String notes, english, signed;
    final Map<String, Item> files = new LinkedHashMap<>();

    static final class Item {
        final String name, sha;
        final int size, source;

        Item(JSONObject row, int revision) throws Exception {
            name = row.getString("name");
            sha = row.getString("sha");
            size = row.getInt("size");
            source = row.getInt("source");
            boolean patch = name.matches("variants/[A-Za-z0-9_-]{1,100}\\.gz");
            require(patch || name.equals("variants.json") || name.equals("groups.json") || name.equals("labels-en.json"));
            require(sha.matches("[a-f0-9]{64}") && source >= 0 && source <= revision);
            require(size > 0 && size <= (patch ? 64_000_000 : 2_000_000));
        }
    }

    ResourceManifest(String envelope, byte[] publicKey) throws Exception {
        require(envelope.length() <= LIMIT);
        JSONObject wrapper = new JSONObject(envelope);
        byte[] payload = Base64.getDecoder().decode(wrapper.getString("payload"));
        Signature verifier = Signature.getInstance("SHA256withECDSA");
        verifier.initVerify(KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(publicKey)));
        verifier.update(payload);
        if (!verifier.verify(Base64.getDecoder().decode(wrapper.getString("signature"))))
            throw new SecurityException("Resource signature mismatch");
        JSONObject root = new JSONObject(new String(payload, StandardCharsets.UTF_8));
        require("local.bd2.costumes.resources.v1".equals(root.getString("channel")));
        revision = root.getInt("revision");
        minCode = root.getInt("minCode");
        notes = root.getString("notes");
        english = root.getString("english");
        require(revision >= 0 && minCode >= 33 && notes.length() <= 1200 && english.length() <= 1200);
        JSONArray entries = root.getJSONArray("files");
        require(entries.length() <= 512);
        long size = 0;
        for (int i = 0; i < entries.length(); i++) {
            Item file = new Item(entries.getJSONObject(i), revision);
            require(files.put(file.name, file) == null);
            size += file.size;
        }
        require(size <= 256_000_000 && files.containsKey("groups.json") && files.containsKey("variants.json")
                && files.containsKey("labels-en.json"));
        signed = envelope;
    }

    static void require(boolean valid) throws IOException {
        if (!valid) throw new IOException("Invalid resource package");
    }
}
