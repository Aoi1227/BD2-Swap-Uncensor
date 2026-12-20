package local.bd2.costumes;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/** Only unreferenced, verified, modified catalogs are eligible. Never touches game folders. */
final class BackupInventory {
    final Map<String, Long> eligible = new LinkedHashMap<>();
    int count;
    long total, reclaimable;
    boolean uncertain;

    private static boolean regular(File file) {
        return Files.isRegularFile(file.toPath(), LinkOption.NOFOLLOW_LINKS);
    }

    static BackupInventory scan(File dir, CatalogMigration migration) throws IOException {
        BackupInventory result = new BackupInventory();
        Set<String> keep = new HashSet<>();
        File[] entries = dir.listFiles();
        if (entries == null) throw new IOException("备份记录损坏。");
        for (File file : entries) {
            String name = file.getName();
            if (name.matches("backup-[a-f0-9]{64}\\.json") && regular(file)) {
                result.count++;
                result.total += file.length();
            }
            if (!name.startsWith("last-install") && !name.equals("receipt.tmp")) continue;
            if (!regular(file) || file.length() > 256) { result.uncertain = true; continue; }
            String receipt = new String(Files.readAllBytes(file.toPath()), StandardCharsets.US_ASCII).trim();
            if (!receipt.matches("[a-f0-9]{64}\\n[a-f0-9]{64}")) { result.uncertain = true; continue; }
            for (String hash : receipt.split("\n")) keep.add(hash);
        }
        // An incomplete/absent receipt could mean a failed write. Do not infer eligibility by age.
        if (keep.isEmpty()) result.uncertain = result.count != 0;
        if (result.uncertain) return result;
        for (File file : entries) {
            String name = file.getName();
            if (!name.matches("backup-[a-f0-9]{64}\\.json") || !regular(file)
                    || !migration.isCatalogSize(file.length())) continue;
            String hash = name.substring(7, 71);
            if (keep.contains(hash)) continue;
            try {
                byte[] bytes = Files.readAllBytes(file.toPath());
                if (!CatalogPatch.hash(bytes).equals(hash)) continue;
                CatalogMigration.State snapshot = migration.inspect(bytes);
                for (boolean active : snapshot.active) if (active) {
                    result.eligible.put(name, (long) bytes.length);
                    result.reclaimable += bytes.length;
                    break;
                }
            } catch (IOException | RuntimeException unknown) {
                // Unrecognized versions, inaccessible files and delta backups must be retained.
            }
        }
        return result;
    }

    long clean(File dir, CatalogMigration migration) throws IOException {
        BackupInventory fresh = scan(dir, migration);
        long freed = 0;
        for (Map.Entry<String, Long> item : fresh.eligible.entrySet()) {
            if (!item.getValue().equals(eligible.get(item.getKey()))) continue;
            File file = new File(dir, item.getKey());
            if (regular(file) && file.delete()) freed += item.getValue();
        }
        return freed;
    }
}
