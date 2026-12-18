package local.bd2.costumes;

import java.io.File;
import java.io.IOException;

/** A single input snapshot. The same temporary filename is reused between resources. */
final class BundleCheck {
    private final SkinVariant row;
    private final BundleVersions.Entry entry;
    private final boolean install;
    private long size = -1;
    private String sha256, md5;
    private File input;

    BundleCheck(SkinVariant row, BundleVersions versions, boolean install) {
        this.row = row;
        this.entry = versions.lookup(row.path);
        this.install = install;
    }

    // Call only after a successful read. A failed read can leave an incomplete temporary file.
    String capture(File file) throws IOException {
        input = file;
        size = file.length();
        sha256 = PhoneCatalog.hash(file);
        return sha256;
    }

    private String actualMd5() throws Exception {
        if (md5 == null && input != null && input.isFile()) md5 = PhoneCatalog.md5(input);
        return md5;
    }

    boolean isOfficial() throws Exception {
        return !row.officialMd5.isEmpty() && row.officialMd5.equalsIgnoreCase(actualMd5());
    }

    private static String digest(String value, int length) {
        return value != null && value.length() == length && value.matches("[0-9a-fA-F]+") ? value : "-";
    }

    void report(DiagnosticLog log, String reason, Throwable error) {
        log.failure(reason + " · " + row.label, error);
        // MD5 is diagnostic only. Never let a missing temporary file or MD5 provider hide the failure.
        try { actualMd5(); } catch (Exception unavailable) { /* leave unknown */ }
        log.event("实际字节数 " + (size < 0 ? "-" : size));
        log.event("清单字节数 " + (entry.size < 0 ? "-" : entry.size));
        log.event("实际 SHA-256 " + digest(sha256, 64));
        log.event((install ? "预期底包 SHA-256 " : "预期已安装 SHA-256 ")
                + digest(install ? row.before : row.after, 64));
        log.event("实际 MD5 " + digest(md5, 32));
        log.event("游戏清单 MD5 " + digest(entry.md5, 32));
        log.event("补丁底包 MD5 " + digest(row.officialMd5, 32));
        if (md5 != null && !digest(entry.md5, 32).equals("-")) {
            log.event(md5.equalsIgnoreCase(entry.md5) ? "文件与游戏清单 MD5 一致" : "文件与游戏清单 MD5 不同");
        }
    }
}
