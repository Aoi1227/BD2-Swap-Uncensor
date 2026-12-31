package local.bd2.costumes;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPOutputStream;
import org.json.JSONObject;

/** Offline checks. All changes are confined to a temporary test directory. */
public final class VerifyDashboard {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }

    private static CatalogPatch patch(String name) throws Exception {
        return new CatalogPatch(Files.readString(Path.of("app/src/main/assets/" + name + ".json")));
    }

    private static String save(Path dir, byte[] catalog) throws Exception {
        String sha = CatalogPatch.hash(catalog);
        Files.write(dir.resolve("backup-" + sha + ".json"), catalog);
        return sha;
    }

    static void backups(Path dir, String input) throws Exception {
        CatalogPatch builtin = patch("groups");
        CatalogMigration migration = new CatalogMigration(builtin, builtin, patch("groups-2.2.2"), patch("groups-2.0.15"),
                patch("groups-2.0.13"), patch("groups-2.0.2"), patch("legacy-groups"));
        byte[] catalog = Files.readAllBytes(Path.of(input));
        CatalogMigration.State original = migration.inspect(catalog);
        String pristine = save(dir, catalog);
        String[] digests = new String[4];
        for (int i = 0; i < digests.length; ++i) {
            original.rules.setGroup(catalog, i, true);
            digests[i] = save(dir, catalog);
        }
        check(original.rules.inspect(catalog)[3]);
        String unknown = save(dir, "unrelated".getBytes());
        check(BackupInventory.scan(dir.toFile(), migration).uncertain);
        Path normal = dir.resolve("last-install.txt");
        Path uu = dir.resolve("last-install-" + "a".repeat(64) + ".txt");
        Files.writeString(normal, digests[0] + "\n" + digests[1] + "\n");
        Files.writeString(uu, digests[2] + "\n" + "f".repeat(64));
        BackupInventory before = BackupInventory.scan(dir.toFile(), migration);
        check(before.count == 6 && before.eligible.size() == 1 && before.reclaimable == catalog.length);
        Path pending = dir.resolve("receipt.tmp");
        Files.writeString(pending, "broken");
        check(before.clean(dir.toFile(), migration) == 0);
        Files.writeString(pending, digests[3] + "\n" + "c".repeat(64));
        check(before.clean(dir.toFile(), migration) == 0);
        Files.delete(pending);
        check(before.clean(dir.toFile(), migration) == catalog.length);
        for (String sha : new String[]{pristine, digests[0], digests[1], digests[2], unknown})
            check(Files.isRegularFile(dir.resolve("backup-" + sha + ".json")));
        check(BackupInventory.scan(dir.toFile(), migration).eligible.isEmpty());
        check(pristine.equals(PhoneCatalog.hash(new File(input))));
        System.out.println("Protected original, active undo records, UU, pending writes, damaged receipts and unknown files.");
    }

    static void staging(Path root) throws Exception {
        Path input = Files.writeString(root.resolve("current"), "abc");
        Path output = Files.writeString(root.resolve("next"), "abcdef");
        Path staging;
        try (PreparedBatch batch = new PreparedBatch(root.toFile())) {
            staging = batch.staging.toPath();
            batch.stage(0, input.toFile(), output.toFile(), "from", "to");
            check(batch.items.size() == 1 && batch.growth == 3);
            check(Files.readString(batch.items.get(0).input.toPath()).equals("abc"));
            check(Files.readString(batch.items.get(0).output.toPath()).equals("abcdef"));
            Files.writeString(input, "123456");
            Files.writeString(output, "0");
            batch.stage(1, input.toFile(), output.toFile(), "x", "y");
            check(batch.items.size() == 2 && batch.growth == 3);
        }
        check(staging.toFile().list().length == 0);
        Files.writeString(staging.resolve("42.before"), "interrupted");
        Files.writeString(staging.resolve("other"), "untouched");
        try (PreparedBatch restarted = new PreparedBatch(root.toFile())) {
            check(staging.toFile().list().length == 1 && Files.exists(staging.resolve("other")));
        }
        Files.delete(staging.resolve("other"));
        Files.delete(staging);
        ByteArrayOutputStream compressed = new ByteArrayOutputStream();
        try (DataOutputStream data = new DataOutputStream(new GZIPOutputStream(compressed))) {
            for (int value : new int[]{3,1,0,3,0,3,0}) data.writeInt(value);
            data.writeBytes("abc");
        }
        Files.writeString(input, "original");
        try {
            BundleDelta.apply(new ByteArrayInputStream(compressed.toByteArray()), input.toFile(), output.toFile(),
                    size -> { check(size == 3); throw new IOException("ENOSPC"); });
            throw new AssertionError("Expected storage rejection");
        } catch (IOException e) { check(e.getMessage().equals("ENOSPC")); }
        check(Files.readString(input).equals("original"));
        BundleDelta.apply(new ByteArrayInputStream(compressed.toByteArray()), input.toFile(), output.toFile(),
                size -> check(size == 3));
        check(Files.readString(output).equals("abc"));
        System.out.println("Batch growth, isolated staging, interrupted cleanup and space guard passed.");
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("bd2-inventory");
        try {
            staging(dir);
            Files.delete(dir.resolve("current"));
            Files.delete(dir.resolve("next"));
            backups(dir, args[0]);
            org.json.JSONArray rows = new org.json.JSONArray(Files.readString(Path.of("app/local-assets/variants.json")));
            JSONObject english = new JSONObject(Files.readString(Path.of("app/src/main/assets/labels-en.json")))
                    .getJSONObject("variants");
            for (int i = 0; i < rows.length(); i++) {
                SkinVariant variant = new SkinVariant(rows.getJSONObject(i));
                String[] name = variant.label.split(" ", 2);
                String[] zh = MainActivity.scanLabel(variant.label, false);
                check(zh[0].equals("正在处理 " + name[0].replace("·", " · ")) && zh[1].equals(name[1]));
                String translated = english.getString(name[0]);
                String[] en = MainActivity.scanLabel(translated + " · Interaction 2", true);
                check(en[0].equals("Checking " + translated) && en[1].equals("Interaction 2"));
                check(VariantState.known(variant, variant.before) == VariantState.READY);
                check(VariantState.known(variant, variant.after) == VariantState.INSTALLED);
                for (String old : variant.previous.keySet()) check(VariantState.known(variant, old) == VariantState.LEGACY);
                check(!VariantState.known(variant, "unknown").available);
            }
            System.out.println("Resource states and bilingual scan headings verified for " + rows.length() + " items.");
        } finally {
            try (DirectoryStream<Path> children = Files.newDirectoryStream(dir)) {
                for (Path child : children) if (Files.isRegularFile(child)) Files.delete(child);
            }
            Files.delete(dir);
        }
    }
}
