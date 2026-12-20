package local.bd2.costumes;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;
import static local.bd2.costumes.Troubleshooting.*;

/** Offline regression checks. Uses only synthetic data and never touches a game installation. */
public final class VerifyTroubleshooting {
    private static void expect(boolean value) {
        if (!value) throw new AssertionError();
    }

    private static void check(Troubleshooting expected, String detail) {
        expect(classify("操作中断", new IOException("wrapped", new IOException(detail))) == expected);
    }

    public static void main(String[] args) throws Exception {
        expect(classify("Shizuku 版本过旧，请使用当前版本。", null) == VERSION);
        expect(classify("请先在 Shizuku 中通过无线调试启动服务，再回到这里。", null) == OFFLINE);
        expect(classify("请在 Shizuku 的应用管理中授权本应用，然后重试。", null) == AUTH);
        check(BIND, "连接 Shizuku 服务超时。请确认服务仍在运行后重试。");
        check(BIND, "Shizuku 子服务启动失败。");
        check(OFFLINE, "Shizuku 未连接，请启动服务后重试。");
        check(SPACE, "/private/file ENOSPC");
        check(ACCESS, "EACCES (Permission denied)");
        check(MISSING, "找不到对应的游戏资源文件，请检查资源下载状态和版本。");
        check(RUNNING, "请从系统设置强行停止网易 UU 和游戏后重试。");
        check(CATALOG, "资源索引版本不匹配，或含有其他方式改过的条目。没有写入文件。");
        check(STALE, "The game catalog changed. Read phone status again.");
        check(STALE, "游戏索引已发生其他变化，为保留现有资源，恢复已停止。");
        check(RECOVERY, "写入和自动恢复失败，原始备份仍保存在应用内。");
        check(ROLLBACK, "写入失败，已恢复本次操作前的索引。");
        check(BACKUP, "差分备份校验失败。");
        check(PATCH, "成品校验失败");
        check(OTHER, "/private/unknown");
        for (Troubleshooting advice : values()) {
            expect(!advice.zhTitle.isEmpty() && !advice.zhBody.isEmpty());
            expect(!advice.enTitle.isEmpty() && !advice.enBody.isEmpty());
            expect((advice.enTitle + advice.enBody).codePoints()
                    .noneMatch(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN));
        }

        Path dir = Files.createTempDirectory("bd2-hints");
        File input = Files.writeString(dir.resolve("local-only"), "abc").toFile();
        String id = "a".repeat(32), hash = "b".repeat(32);
        JSONObject entry = new JSONObject().put("bundleName", id).put("hash", hash).put("fileHash", "3".repeat(32));
        JSONObject manifest = new JSONObject().put("bundles", new JSONArray().put(entry));
        BundleVersions current = new BundleVersions(manifest.toString());
        JSONObject row = new JSONObject().put("path", id + "/" + hash).put("before", "1".repeat(64))
                .put("after", "2".repeat(64)).put("pristine", true).put("officialMd5", "3".repeat(32))
                .put("apply", "a.gz").put("restore", "b.gz").put("previous", new JSONObject());
        DiagnosticLog log = new DiagnosticLog(dir.toFile(), "Android");
        log.start("正在检查游戏文件…");
        for (int i = 0; i < 21; i++) {
            BundleCheck check = new BundleCheck(new SkinVariant(row.put("label", "角色" + i)), current, true);
            check.capture(input);
            check.report(log, "资源底包不匹配", null);
            check.report(log, "资源处理失败", new IllegalStateException("资源版本不符，已跳过"));
        }
        log.failure("操作中断", new IOException("写入和自动恢复失败，原始备份仍保存在应用内。"));
        log.finish();
        Map<Troubleshooting, Set<String>> batch = log.hints();
        expect(batch.size() == 2 && batch.keySet().iterator().next() == RECOVERY);
        expect(batch.get(MODIFIED).size() == 21);
        String saved = log.latest();
        log.start("新操作");
        log.finish();
        expect(log.hints().isEmpty() && saved.equals(log.latest()) && batch.size() == 2);

        SkinVariant variant = new SkinVariant(row);
        for (String checksum : new String[]{"900150983CD24FB0D6963F7D28E17F72", "/private", ""}) {
            entry.put("fileHash", checksum);
            BundleCheck check = new BundleCheck(variant, new BundleVersions(manifest.toString()), false);
            check.capture(input);
            log.start("检查");
            check.report(log, "资源处理失败", new IllegalStateException("资源版本不符，已跳过"));
            log.finish();
            expect(log.hints().containsKey(checksum.length() == 32 ? ORIGINAL : UNKNOWN_VERSION));
            expect(!log.latest().contains("/private"));
        }
        log.start("检查");
        BundleCheck missing = new BundleCheck(variant, new BundleVersions(), false);
        missing.report(log, "资源读取失败", new IOException("找不到对应的游戏资源文件，请检查资源下载状态和版本。"));
        missing.report(log, "底包已更新", null);
        log.failure("操作中断", new IOException("找不到对应的游戏资源文件，请检查资源下载状态和版本。"));
        log.finish();
        expect(log.hints().keySet().equals(Set.of(MISSING, UPDATED)));
        expect(!log.hints().get(MISSING).isEmpty());
        Files.delete(input.toPath());
        Files.delete(dir.resolve("latest-diagnostic.txt"));
        Files.delete(dir);
        System.out.println("Passed bilingual hints, nested errors, resource classification, 21-item grouping and reset.");
    }
}
