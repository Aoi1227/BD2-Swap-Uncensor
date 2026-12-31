package local.bd2.costumes;

import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;

final class PhoneCatalog {
    static final class ResourceReadException extends IOException {
        ResourceReadException(String detail) { super(detail); }
        ResourceReadException(IOException cause) { super(cause.getMessage(), cause); }
    }

    private final File directory;
    private final ShizukuLink link;
    private final DiagnosticLog diagnostics;
    private String gameDirectory;
    final File current;
    final File next;

    PhoneCatalog(File directory, ShizukuLink link, DiagnosticLog diagnostics, String gameDirectory) {
        this.directory = directory;
        this.link = link;
        this.diagnostics = diagnostics;
        current = new File(directory, "catalog-current.tmp");
        next = new File(directory, "catalog-next.tmp");
        this.gameDirectory = gameDirectory;
    }

    String gameDirectory() { return gameDirectory; }
    void setGameDirectory(String path) { gameDirectory = path; }
    String[] findGameDirectories() throws Exception { return link.connect().findGameDirectories(); }
    String[] findHostedDirectories(String host) throws Exception { return link.connect().findHostedDirectories(host); }

    void preflight(long growth) throws Exception {
        check(link.connect().checkWrite(gameDirectory, growth));
        requireSpace(growth);
    }

    void requireSpace(long bytes) throws IOException {
        if (directory.getUsableSpace() < bytes + 8L * 1024 * 1024) throw new IOException("ENOSPC");
    }

    void read() throws Exception { read(null); }

    void read(String bundlePath) throws Exception {
        diagnostics.event(bundlePath == null ? "请求读取游戏资源索引" :
                GameDirectory.BUNDLE_LIST.equals(bundlePath) ? "请求读取资源版本清单" : "请求读取游戏资源包");
        ICatalogService service = link.connect();
        int mode = ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_TRUNCATE | ParcelFileDescriptor.MODE_WRITE_ONLY;
        try (ParcelFileDescriptor file = ParcelFileDescriptor.open(current, mode)) {
            String detail = service.readFile(gameDirectory, bundlePath, file);
            if (detail != null) throw new ResourceReadException(detail);
        }
        diagnostics.event("游戏文件读取完成");
    }

    void apply(String from, String to) throws Exception {
        preflight(Math.max(0L, next.length() - current.length()));
        File backup = backup(from);
        if (!backup.isFile()) Files.move(current.toPath(), backup.toPath());
        if (!hash(backup).equals(from)) throw new IOException("备份校验失败。");
        File temporaryReceipt = new File(directory, "receipt.tmp");
        Files.write(temporaryReceipt.toPath(), (from + "\n" + to + "\n").getBytes(StandardCharsets.US_ASCII));
        replace(null, backup, next, from, to);
        Files.move(temporaryReceipt.toPath(), receipt().toPath(), StandardCopyOption.REPLACE_EXISTING);
    }

    boolean restore() throws Exception {
        File receipt = receipt();
        if (!receipt.isFile()) throw new IOException("没有找到本应用写入前的备份。");
        String[] state = new String(Files.readAllBytes(receipt.toPath()), StandardCharsets.US_ASCII).trim().split("\n");
        if (state.length != 2) throw new IOException("备份记录损坏。");
        for (String value : state) if (!value.matches("[a-f0-9]{64}")) throw new IOException("备份记录损坏。");
        String existing = hash(current);
        if (existing.equals(state[0])) return false;
        if (!existing.equals(state[1])) throw new IOException("游戏索引已发生其他变化，为保留现有资源，恢复已停止。");
        File backup = backup(state[0]);
        if (!backup.isFile() || !hash(backup).equals(state[0])) throw new IOException("备份校验失败。");
        replace(null, current, backup, existing, state[0]);
        return true;
    }

    private File backup(String hash) { return new File(directory, "backup-" + hash + ".json"); }

    void checkBundleBackup(String from) throws IOException {
        File original = backup(from);
        if (original.exists() && (!original.isFile() || !hash(original).equals(from)))
            throw new IOException("差分备份校验失败。");
    }

    private File receipt() {
        String name = "last-install";
        if (!GameDirectory.DEFAULT.equals(gameDirectory)) {
            name += "-" + CatalogPatch.hash(gameDirectory.getBytes(StandardCharsets.UTF_8));
        }
        return new File(directory, name + ".txt");
    }

    void replaceBundle(String bundlePath, String from, String to, File input, File output) throws Exception {
        File backup = backup(from);
        if (!backup.isFile()) Files.move(input.toPath(), backup.toPath());
        if (!hash(backup).equals(from)) throw new IOException("差分备份校验失败。");
        replace(bundlePath, backup, output, from, to);
    }

    private void replace(String bundlePath, File old, File replacement, String from, String to) throws Exception {
        diagnostics.event(bundlePath == null ? "请求写入游戏资源索引" : "请求写入游戏资源包");
        ICatalogService service = link.connect();
        try (ParcelFileDescriptor original = ParcelFileDescriptor.open(old, ParcelFileDescriptor.MODE_READ_ONLY);
             ParcelFileDescriptor updated = ParcelFileDescriptor.open(replacement, ParcelFileDescriptor.MODE_READ_ONLY)) {
            check(service.replaceFile(gameDirectory, bundlePath, original, updated, from, to));
        }
        diagnostics.event("游戏文件写入完成");
    }

    private static void check(String detail) throws IOException {
        if (detail != null) throw new IOException(detail);
    }

    static String hash(File file) throws IOException { return fileDigest(file, CatalogPatch.digest()); }

    static String md5(File file) throws Exception {
        return fileDigest(file, MessageDigest.getInstance("MD5"));
    }

    private static String fileDigest(File file, MessageDigest digest) throws IOException {
        try (FileInputStream input = new FileInputStream(file)) { return hash(input, digest); }
    }

    static String hash(FileInputStream input) throws IOException { return hash(input, CatalogPatch.digest()); }

    private static String hash(FileInputStream input, MessageDigest digest) throws IOException {
        byte[] chunk = new byte[65536];
        for (int read; (read = input.read(chunk)) >= 0;) digest.update(chunk, 0, read);
        StringBuilder hex = new StringBuilder();
        for (byte value : digest.digest()) hex.append(String.format(java.util.Locale.ROOT, "%02x", value & 0xff));
        return hex.toString();
    }

}
