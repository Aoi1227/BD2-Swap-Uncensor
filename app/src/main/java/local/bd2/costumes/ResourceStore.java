package local.bd2.costumes;

import static local.bd2.costumes.ResourceManifest.require;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/** Private content-addressed files. One atomic pointer change activates a complete signed set. */
final class ResourceStore {
    interface Assets { InputStream open(String name) throws IOException; }
    interface Fetch { InputStream open(ResourceManifest.Item item) throws IOException; }
    interface Progress { void bytes(long done, long total); }
    static final class Incompatible extends IOException {}
    static final class Plan {
        final ResourceManifest target;
        final Map<String, ResourceManifest.Item> needed = new LinkedHashMap<>();
        long bytes;
        Plan(ResourceManifest target) { this.target = target; }
    }

    private final File dir, state;
    private final Assets bundled;
    private final int code;
    private final byte[] key;
    private ResourceManifest active, previous;
    private int highest;
    boolean recovered;

    ResourceStore(File dir, Assets bundled, int code) throws Exception {
        this.dir = dir;
        this.state = new File(dir, "active.json");
        this.bundled = bundled;
        this.code = code;
        key = read(bundled.open("resources-public.der"), 2048);
        if (!state.isFile()) return;
        try {
            JSONObject saved = new JSONObject(text(Files.newInputStream(state.toPath()), 1_200_000));
            highest = saved.getInt("highest");
            try { previous = savedVersion(saved.getString("previous")); }
            catch (Exception badPrevious) { previous = null; }
            try { active = savedVersion(saved.getString("active")); }
            catch (Exception damaged) {
                active = previous;
                previous = null;
                recovered = true;
            }
            highest = Math.max(highest, revision());
        } catch (Exception damaged) {
            recovered = true;
            active = previous = null;
        }
    }

    private ResourceManifest savedVersion(String raw) throws Exception {
        if (raw.isEmpty()) return null;
        ResourceManifest saved = new ResourceManifest(raw, key);
        require(saved.revision > 0 && saved.minCode <= code);
        for (ResourceManifest.Item file : saved.files.values()) {
            if (file.source > 0) require(blob(file).length() == file.size);
        }
        validate(saved);
        return saved;
    }

    int revision() { return active == null ? 0 : active.revision; }
    int previousRevision() { return previous == null ? 0 : previous.revision; }
    private File blob(ResourceManifest.Item file) { return new File(dir, file.sha + ".bin"); }

    InputStream open(String name) throws IOException {
        if (active == null || (!active.files.containsKey(name) && !name.startsWith("variants/")))
            return bundled.open(name);
        return open(active, name);
    }

    private InputStream open(ResourceManifest version, String name) throws IOException {
        ResourceManifest.Item file = version.files.get(name);
        require(file != null);
        if (file.source == 0) return bundled.open(name);
        File cached = blob(file);
        require(cached.length() == file.size && PhoneCatalog.hash(cached).equals(file.sha));
        return Files.newInputStream(cached.toPath());
    }

    static byte[] read(InputStream source, int limit) throws IOException {
        try (InputStream in = source; ByteArrayOutputStream data = new ByteArrayOutputStream()) {
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) >= 0;) {
                require(data.size() + n <= limit);
                data.write(buf, 0, n);
            }
            return data.toByteArray();
        }
    }

    static String text(InputStream source, int limit) throws IOException {
        return new String(read(source, limit), StandardCharsets.UTF_8);
    }

    // Check the bundled files on the worker too. A source-only APK may not have the full baseline.
    Plan plan(String signed) throws Exception {
        ResourceManifest candidate = new ResourceManifest(signed, key);
        if (candidate.minCode > code) throw new Incompatible();
        if (candidate.revision <= revision() || candidate.revision < highest) return null;
        Plan plan = new Plan(candidate);
        // A newer full APK can already contain every file in a standalone update.
        boolean alreadyBundled = active == null;
        for (ResourceManifest.Item file : candidate.files.values()) {
            if (file.source == 0) {
                try (InputStream input = bundled.open(file.name)) {
                    if (!matches(input, file)) throw new Incompatible();
                } catch (java.io.FileNotFoundException absent) { throw new Incompatible(); }
            } else {
                if (alreadyBundled) {
                    try (InputStream input = bundled.open(file.name)) {
                        alreadyBundled = matches(input, file);
                    } catch (java.io.FileNotFoundException missing) {
                        alreadyBundled = false;
                    }
                }
                File cached = blob(file);
                if (cached.length() == file.size && PhoneCatalog.hash(cached).equals(file.sha)) continue;
                if (plan.needed.put(file.sha, file) == null) plan.bytes += file.size;
            }
        }
        return alreadyBundled ? null : plan;
    }

    private static boolean matches(InputStream in, ResourceManifest.Item item) throws IOException {
        MessageDigest digest = CatalogPatch.digest();
        byte[] buf = new byte[65536];
        int length = 0;
        for (int n; (n = in.read(buf)) >= 0;) {
            if ((length += n) > item.size) return false;
            digest.update(buf, 0, n);
        }
        return length == item.size && item.sha.equals(CatalogPatch.hex(digest.digest()));
    }

    void install(Plan plan, Fetch fetch, Progress progress) throws Exception {
        require(plan.target.revision > revision() && plan.target.revision >= highest);
        Files.createDirectories(dir.toPath());
        if (dir.getUsableSpace() < plan.bytes + 2_000_000L) throw new IOException("ENOSPC");
        long done = 0;
        for (ResourceManifest.Item file : plan.needed.values()) {
            File temp = File.createTempFile("download-", ".part", dir);
            try {
                for (int attempt = 0; ; attempt++) {
                    try (InputStream input = fetch.open(file); FileOutputStream out = new FileOutputStream(temp)) {
                        byte[] buffer = new byte[65536];
                        int count = 0;
                        for (int n; (n = input.read(buffer)) >= 0;) {
                            if ((count += n) > file.size) throw new SecurityException("Resource size mismatch");
                            out.write(buffer, 0, n);
                            progress.bytes(done + count, plan.bytes);
                        }
                        require(count == file.size);
                        out.getFD().sync();
                        break;
                    } catch (IOException interrupted) {
                        if (attempt >= 1 || Thread.currentThread().isInterrupted()) throw interrupted;
                    }
                }
                if (!PhoneCatalog.hash(temp).equals(file.sha)) throw new SecurityException("Resource digest mismatch");
                replace(temp, blob(file));
                done += file.size;
            } finally { temp.delete(); }
        }
        for (ResourceManifest.Item file : plan.target.files.values()) {
            if (file.source > 0) require(blob(file).length() == file.size && PhoneCatalog.hash(blob(file)).equals(file.sha));
        }
        validate(plan.target);
        activate(plan.target, active);
    }

    void rollback() throws Exception {
        require(active != null);
        if (previous != null) {
            validate(previous);
            for (ResourceManifest.Item file : previous.files.values()) {
                if (file.source > 0) require(PhoneCatalog.hash(blob(file)).equals(file.sha));
            }
        }
        activate(previous, null);
    }

    private void activate(ResourceManifest target, ResourceManifest backup) throws Exception {
        int high = Math.max(highest, target == null ? 0 : target.revision);
        JSONObject data = new JSONObject().put("highest", high)
                .put("active", target == null ? "" : target.signed)
                .put("previous", backup == null ? "" : backup.signed);
        File temp = File.createTempFile("state-", ".part", dir);
        try {
            try (FileOutputStream out = new FileOutputStream(temp)) {
                out.write(data.toString().getBytes(StandardCharsets.UTF_8));
                out.getFD().sync();
            }
            replace(temp, state);
        } finally { temp.delete(); }
        active = target;
        previous = backup;
        highest = high;
        Set<String> keep = new HashSet<>();
        for (ResourceManifest version : new ResourceManifest[]{active, previous}) {
            if (version != null) for (ResourceManifest.Item file : version.files.values())
                if (file.source > 0) keep.add(file.sha + ".bin");
        }
        File[] files = dir.listFiles();
        if (files != null) for (File file : files) {
            String name = file.getName();
            if ((name.matches("[a-f0-9]{64}\\.bin") && !keep.contains(name)) || name.endsWith(".part")) file.delete();
        }
    }

    private static void replace(File from, File to) throws IOException {
        Files.move(from.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    private void validate(ResourceManifest version) throws Exception {
        CatalogPatch next = new CatalogPatch(text(open(version, "groups.json"), 2_000_000));
        CatalogPatch base = new CatalogPatch(text(bundled.open("groups.json"), 2_000_000));
        // Existing catalogs use the same indices for their UI controls. New groups are append-only.
        require(next.groups.size() >= base.groups.size() && next.groups.size() <= 600);
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < next.groups.size(); i++) {
            CatalogPatch.Group group = next.groups.get(i);
            require(group.category.matches("skin|skill|lobby") && !group.edits.isEmpty()
                    && ids.add(group.id + "/" + group.category));
            if (i < base.groups.size()) {
                CatalogPatch.Group old = base.groups.get(i);
                require(group.id.equals(old.id) && group.category.equals(old.category)
                        && group.inlets.size() == old.inlets.size());
                for (int j = 0; j < old.inlets.size(); j++)
                    require(group.inlets.get(j).options == old.inlets.get(j).options);
            }
            for (CatalogPatch.CgInlet inlet : group.inlets)
                require(inlet.options > 0 && inlet.defaultChoice >= 0 && inlet.defaultChoice < inlet.options);
            for (CatalogPatch.Edit edit : group.edits) {
                require(edit.offset >= 0 && (long) edit.offset + edit.original.length <= next.size
                        && edit.original.length == edit.swapped.length && edit.inlet < group.inlets.size());
                if (edit.inlet >= 0) {
                    require(edit.alternatives.length == group.inlets.get(edit.inlet).options);
                    for (byte[] alt : edit.alternatives) require(alt.length == edit.original.length);
                }
            }
        }
        JSONObject labels = new JSONObject(text(open(version, "labels-en.json"), 2_000_000));
        labels.getJSONObject("groups");
        labels.getJSONObject("variants");
        JSONArray variants = new JSONArray(text(open(version, "variants.json"), 2_000_000));
        Set<String> paths = new HashSet<>();
        for (int i = 0; i < variants.length(); i++) {
            SkinVariant row = new SkinVariant(variants.getJSONObject(i));
            require(row.path.matches("[a-f0-9]{32}/[a-f0-9]{32}") && paths.add(row.path)
                    && row.before.matches("[a-f0-9]{64}") && row.after.matches("[a-f0-9]{64}"));
            require(version.files.containsKey("variants/" + row.apply) && version.files.containsKey("variants/" + row.restore));
            for (String old : row.previous.values()) require(version.files.containsKey("variants/" + old));
        }
    }
}
