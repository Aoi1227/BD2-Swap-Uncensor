package local.bd2.costumes;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

final class DiagnosticLog {
    private static final int MAX_CHARS = 40_000;
    private static final List<String> PUBLIC_MESSAGES = Arrays.asList(
            "游戏资源索引大小不匹配，请使用与补丁对应的资源版本。",
            "资源索引版本不匹配，或含有其他方式改过的条目。没有写入文件。",
            "找不到对应的游戏资源文件，请检查资源下载状态和版本。",
            "资源文件大小超出支持范围。",
            "资源文件大小不匹配。",
            "备份或替换索引校验失败。",
            "资源文件已有变化，请重试。",
            "请从系统设置强行停止游戏后重试。",
            "请从系统设置强行停止网易 UU 和游戏后重试。",
            "无法确认网易 UU 和游戏已停止。",
            "请从系统设置强行停止加速器和游戏后重试。",
            "无法确认加速器和游戏已停止。",
            "连接 Shizuku 服务超时。请确认服务仍在运行后重试。",
            "Shizuku 子服务启动失败。",
            "Shizuku 未连接，请启动服务后重试。",
            "写入和自动恢复失败，原始备份仍保存在应用内。",
            "写入失败，已恢复本次操作前的索引。",
            "没有找到本应用写入前的备份。",
            "备份记录损坏。",
            "游戏索引已发生其他变化，为保留现有资源，恢复已停止。",
            "备份校验失败。",
            "差分备份校验失败。",
            "升级前的底包校验失败",
            "缺少官方底包，已跳过",
            "资源版本不符，已跳过",
            "成品校验失败");

    private final Path file;
    private final String environment;
    private StringBuilder pending;
    private long started;
    private boolean failed, truncated;
    private String latest;
    private final Set<String> reportedStacks = new HashSet<>();
    private final Map<Troubleshooting, Set<String>> hints = new EnumMap<>(Troubleshooting.class);

    DiagnosticLog(File directory, String environment) {
        file = new File(directory, "latest-diagnostic.txt").toPath();
        this.environment = environment;
        try {
            if (Files.size(file) <= MAX_CHARS * 4L) {
                latest = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            }
        } catch (IOException unavailable) {
            // No saved report is required to use the app.
        }
    }

    synchronized void start(String operation) {
        started = System.nanoTime();
        failed = false;
        truncated = false;
        reportedStacks.clear();
        hints.clear();
        pending = new StringBuilder("BD2 Swap & Uncensor · 诊断日志\n");
        append("时间（UTC） " + Instant.now());
        append(environment);
        append("操作 " + operation);
    }

    synchronized void event(String step) {
        if (pending == null) return;
        long elapsed = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started);
        append("+" + elapsed + "ms  " + step);
    }

    synchronized void failure(String step, Throwable error) {
        failure(step, error, Troubleshooting.classify(step, error), null);
    }

    synchronized void failure(String step, Throwable error, Troubleshooting hint, String label) {
        if (pending == null) return;
        Set<String> items = hints.computeIfAbsent(hint, unused -> new LinkedHashSet<>());
        if (label != null) items.add(label);
        failed = true;
        event(step);
        for (int depth = 0; error != null && depth < 3; depth++, error = error.getCause()) {
            String message = error.getMessage();
            event(error.getClass().getName() + (PUBLIC_MESSAGES.contains(message) ? " · " + message : ""));
            StringBuilder stack = new StringBuilder();
            int frames = 0;
            for (StackTraceElement frame : error.getStackTrace()) {
                String owner = frame.getClassName();
                if (!owner.startsWith("local.bd2.costumes.") && !owner.startsWith("rikka.shizuku.")
                        && !owner.startsWith("android.os.")) continue;
                stack.append("  at ").append(owner).append('.').append(frame.getMethodName())
                        .append(':').append(frame.getLineNumber()).append('\n');
                if (++frames == 5) break;
            }
            if (frames > 0 && reportedStacks.add(stack.toString())) {
                for (String frame : stack.toString().split("\n")) event(frame);
            }
        }
    }

    synchronized void finish() {
        if (pending == null) return;
        if (failed) {
            latest = pending.toString();
            try { save(latest); }
            catch (IOException unavailable) {
                // The report is still available for copying in this app session.
            }
        }
        pending = null;
    }

    synchronized String latest() { return latest; }

    // Each operation owns its sets. The next start clears the map, not the previous sets.
    synchronized Map<Troubleshooting, Set<String>> hints() { return new EnumMap<>(hints); }

    private void append(String value) {
        if (truncated) return;
        if (pending.length() + value.length() + 1 > MAX_CHARS - 32) {
            pending.append("后续详情已省略。\n");
            truncated = true;
            return;
        }
        pending.append(value).append('\n');
    }

    private void save(String report) throws IOException {
        Path temporary = Files.createTempFile(file.getParent(), "diagnostic-", ".tmp");
        try {
            Files.write(temporary, report.getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally { Files.deleteIfExists(temporary); }
    }
}
