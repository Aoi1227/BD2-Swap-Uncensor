package local.bd2.costumes;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/** Offline checks using a synthetic manifest and a temporary cache file. */
public final class VerifyBundleDiagnostics {
    private static void expect(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("bd2-log-test");
        File file = Files.writeString(dir.resolve("local-only"), "abc").toFile();
        String md5 = "900150983cd24fb0d6963f7d28e17f72";
        String sha = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
        String name = "a".repeat(32), hash = "b".repeat(32);
        JSONObject bundle = new JSONObject().put("bundleName", name).put("hash", hash)
                .put("size", 3).put("fileHash", md5.toUpperCase(Locale.ROOT));
        JSONObject manifest = new JSONObject().put("version", "20261218114639")
                .put("bundles", new JSONArray().put(bundle));
        BundleVersions versions = new BundleVersions(manifest.toString());
        JSONObject item = new JSONObject().put("label", "角色·服装 技能动画").put("path", name + "/" + hash)
                .put("before", "1".repeat(64)).put("after", "2".repeat(64)).put("pristine", true)
                .put("apply", "a.gz").put("restore", "b.gz").put("previous", new JSONObject())
                .put("officialMd5", "3".repeat(32));
        SkinVariant row = new SkinVariant(item);
        expect(!versions.changed(row.path));
        DiagnosticLog log = new DiagnosticLog(dir.toFile(), "Android");
        log.start("正在核验并安装所选差分…");
        log.event("游戏资源版本 " + versions.version);
        final int failures = 31;
        for (int i = 0; i < failures; ++i) {
            log.event("请求读取游戏资源包");
            log.event("游戏文件读取完成");
            BundleCheck check = new BundleCheck(row, versions, true);
            expect(sha.equals(check.capture(file)) && !check.isOfficial());
            check.report(log, "资源处理失败", new IllegalStateException("资源版本不符，已跳过"));
        }
        log.finish();
        String raw = new DiagnosticLog(dir.toFile(), "Android").latest();
        expect(!raw.contains("已省略") && !raw.contains("local-only"));
        expect(raw.split("VerifyBundleDiagnostics.main", -1).length == 2);
        expect(raw.contains("文件与游戏清单 MD5 一致"));
        String en = DiagnosticReport.render(raw, true, unused -> "Example");
        expect(en.contains("Game resource version 20261218114639"));
        for (String line : new String[]{"Actual SHA-256 " + sha, "Actual bytes 3", "Manifest bytes 3",
                "Actual MD5 " + md5, "Game manifest MD5 " + md5.toUpperCase(Locale.ROOT),
                "Expected base SHA-256 " + row.before, "Patch base MD5 " + row.officialMd5}) {
            expect(en.split(line, -1).length == failures + 1);
        }
        expect(en.codePoints().noneMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN));
        expect(raw.equals(DiagnosticReport.render(raw, false, s -> s)));
        System.out.println(failures + " complete failures in " + raw.length() + " characters, translated to " + en.length());

        manifest.put("version", "private\nvalue");
        bundle.put("hash", "c".repeat(32)).put("fileHash", "/private/file");
        BundleVersions changed = new BundleVersions(manifest.toString());
        expect(changed.changed(row.path) && changed.version.equals("-"));
        log.start("正在核验并恢复所选资源…");
        new BundleCheck(row, changed, false).report(log, "底包已更新", null);
        new BundleCheck(row, new BundleVersions(), false).report(log, "资源读取失败", new IOException("/private"));
        log.finish();
        String restored = DiagnosticReport.render(log.latest(), true, unused -> "Example");
        expect(restored.contains("Expected patched SHA-256 " + row.after));
        expect(restored.contains("Actual bytes -") && restored.contains("Actual MD5 -"));
        expect(!restored.contains(sha) && !restored.contains("private"));
        expect(restored.contains("Game manifest MD5 -") && restored.contains("Manifest bytes -"));
        log.start("正在检查游戏文件…");
        log.finish();
        expect(restored.equals(DiagnosticReport.render(log.latest(), true, unused -> "Example")));
        Files.delete(file.toPath());
        Files.delete(dir.resolve("latest-diagnostic.txt"));
        Files.delete(dir);
        System.out.println("Restore, changed/missing manifests, unread files, retention and redaction passed.");
    }
}
