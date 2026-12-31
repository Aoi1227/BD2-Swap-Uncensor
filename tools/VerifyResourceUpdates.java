package local.bd2.costumes;

import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.security.spec.ECGenParameterSpec;
import java.util.*;
import org.json.*;

/** Exercises the production parser and transaction code using an ephemeral test identity. */
public final class VerifyResourceUpdates {
    private static final Path ASSETS = Path.of("app/src/main/assets");
    private static final Path LOCAL = Path.of("app/local-assets");
    private static final String LABELS = "labels-en.json";
    private static final KeyPair TEST;
    private static String base;
    private static Path dir;
    private static final Map<String, byte[]> files = new HashMap<>();
    static {
        try {
            KeyPairGenerator gen = KeyPairGenerator.getInstance("EC");
            gen.initialize(new ECGenParameterSpec("secp256r1"));
            TEST = gen.generateKeyPair();
        } catch (Exception e) { throw new AssertionError(e); }
    }

    static InputStream original(String name) throws IOException {
        return Files.newInputStream((name.startsWith("variants") ? LOCAL : ASSETS).resolve(name));
    }

    static ResourceStore store() throws Exception {
        return new ResourceStore(dir.toFile(), name -> name.equals("resources-public.der")
                ? new ByteArrayInputStream(TEST.getPublic().getEncoded()) : original(name), 33);
    }

    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    interface Task { void run() throws Exception; }
    static void reject(Task task) {
        try { task.run(); throw new AssertionError("Invalid input accepted"); }
        catch (Exception expected) { }
    }

    static String sign(JSONObject body) throws Exception {
        byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
        Signature signer = Signature.getInstance("SHA256withECDSA");
        signer.initSign(TEST.getPrivate());
        signer.update(payload);
        return new JSONObject().put("payload", Base64.getEncoder().encodeToString(payload))
                .put("signature", Base64.getEncoder().encodeToString(signer.sign())).toString();
    }

    static JSONObject release(int revision, String... changed) throws Exception {
        JSONObject body = new JSONObject(base).put("revision", revision);
        JSONArray entries = body.getJSONArray("files");
        for (int i = 0; i < entries.length(); i++) {
            JSONObject row = entries.getJSONObject(i);
            String name = row.getString("name");
            if (!Arrays.asList(changed).contains(name)) continue;
            String raw = ResourceStore.text(original(name), 2_000_000);
            byte[] data = (raw + " ".repeat(name.equals(LABELS) ? 1 : revision)).getBytes(StandardCharsets.UTF_8);
            String sha = CatalogPatch.hash(data);
            files.put(sha, data);
            row.put("sha", sha).put("size", data.length).put("source", name.equals(LABELS) ? 1 : revision);
        }
        return body;
    }

    static InputStream fetch(ResourceManifest.Item item) {
        return new ByteArrayInputStream(files.get(item.sha));
    }

    public static void main(String[] args) throws Exception {
        dir = Files.createTempDirectory("bd2-updates");
        String signed = Files.readString(Path.of("resources/manifest.json"));
        byte[] publicKey = Files.readAllBytes(ASSETS.resolve("resources-public.der"));
        ResourceManifest baseline = new ResourceManifest(signed, publicKey);
        check(baseline.revision >= 0);
        // The published manifest may target an older APK. Use the actual build for the test baseline.
        Set<String> paths = new TreeSet<>(Arrays.asList("groups.json", LABELS, "variants.json"));
        JSONArray variants = new JSONArray(ResourceStore.text(original("variants.json"), 2_000_000));
        for (int i = 0; i < variants.length(); ++i) {
            JSONObject row = variants.getJSONObject(i);
            paths.add("variants/" + row.getString("apply"));
            paths.add("variants/" + row.getString("restore"));
            JSONObject old = row.getJSONObject("previous");
            for (String key : old.keySet()) paths.add("variants/" + old.getString(key));
        }
        JSONArray rows = new JSONArray();
        for (String name : paths) {
            byte[] bytes = ResourceStore.read(original(name), 64_000_000);
            rows.put(new JSONObject().put("name", name).put("sha", CatalogPatch.hash(bytes))
                    .put("size", bytes.length).put("source", 0));
        }
        base = new JSONObject().put("channel", "local.bd2.costumes.resources.v1").put("revision", 0)
                .put("minCode", 33).put("files", rows).put("notes", "").put("english", "").toString();
        ResourceStore s = store();
        reject(() -> s.plan(signed));
        check(s.plan(sign(new JSONObject(base))) == null);
        JSONObject included = release(1);
        included.getJSONArray("files").getJSONObject(0).put("source", 1);
        check(s.plan(sign(included)) == null);
        JSONObject first = release(1, LABELS);
        String one = sign(first);
        String forged = new JSONObject(one).put("payload", Base64.getEncoder().encodeToString(base.getBytes(StandardCharsets.UTF_8))).toString();
        reject(() -> s.plan(forged));
        reject(() -> s.plan(sign(release(1).put("minCode", 34))));
        JSONObject path = release(1);
        path.getJSONArray("files").getJSONObject(0).put("name", "variants/../bad.gz");
        reject(() -> s.plan(sign(path)));
        check(!ResourceHttp.allowed(new URL("https://github.com.evil.invalid/a"), true));
        check(!ResourceHttp.allowed(new URL("http://github.com/a"), true));
        check(!ResourceHttp.allowed(new URL("https://bad@github.com/a"), true));
        check(ResourceHttp.allowed(new URL("https://release-assets.githubusercontent.com/a"), true));
        ResourceStore.Plan plan = s.plan(one);
        check(plan.needed.size() == 1);
        int[] attempts = {0};
        s.install(plan, item -> {
            if (attempts[0]++ == 0) throw new IOException("connection reset");
            return fetch(item);
        }, (done, total) -> check(done <= total));
        check(attempts[0] == 2 && store().revision() == 1);
        check(ResourceStore.text(store().open(LABELS), 2_000_000).endsWith(" "));
        check(s.plan(one) == null);
        String two = sign(release(2, LABELS, "variants.json"));
        ResourceStore.Plan increment = s.plan(two);
        check(increment.needed.size() == 1);
        reject(() -> s.install(increment, item -> new ByteArrayInputStream(new byte[item.size]), (a,b) -> {}));
        reject(() -> s.install(increment, item -> new ByteArrayInputStream(new byte[0]), (a,b) -> {}));
        check(store().revision() == 1);
        s.install(increment, VerifyResourceUpdates::fetch, (a,b) -> {});
        check(store().revision() == 2 && store().previousRevision() == 1);
        ResourceStore reloaded = store();
        reloaded.rollback();
        check(store().revision() == 1);
        store().rollback();
        check(store().revision() == 0 && store().plan(one) == null);
        ResourceStore fresh = store();
        ResourceStore.Plan skip = fresh.plan(two);
        check(skip.needed.size() == 2);
        fresh.install(skip, VerifyResourceUpdates::fetch, (a,b) -> {});
        ResourceStore.Plan three = fresh.plan(sign(release(3, LABELS, "groups.json")));
        fresh.install(three, VerifyResourceUpdates::fetch, (a,b) -> {});
        check(store().revision() == 3);
        Files.write(dir.resolve(three.needed.keySet().iterator().next() + ".bin"), new byte[]{1});
        ResourceStore recovered = store();
        check(recovered.recovered && recovered.revision() == 2);
        Files.writeString(dir.resolve("active.json"), "{");
        check(store().revision() == 0 && store().recovered);
        try (DirectoryStream<Path> items = Files.newDirectoryStream(dir)) {
            for (Path item : items) Files.delete(item);
        }
        Files.delete(dir);
        System.out.println("Verified signed baseline, host filtering, tamper rejection, incremental and skipped revisions, retry, offline restart, recovery and rollback.");
    }
}
