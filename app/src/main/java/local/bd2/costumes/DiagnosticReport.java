package local.bd2.costumes;

import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class DiagnosticReport {
    private static final String[][] MESSAGES = {
            {"BD2 Swap & Uncensor · 诊断日志", "BD2 Swap & Uncensor · Diagnostics"},
            {"初始化 App", "Initializing the app"},
            {"服装索引校验失败", "Costume catalog verification failed"},
            {"备份管理", "Manage backups"},
            {"备份检查失败", "Backup check failed"},
            {"更新应用资源", "Updating app resources"},
            {"资源切换失败", "Could not switch resources"},
            {"无法初始化资源规则", "Could not load the resource rules"},
            {"正在恢复本工具管理的游戏资源…", "Restoring game resources managed by this app…"},
            {"正在检查备份并恢复…", "Checking the backup and restoring…"},
            {"正在检查游戏文件…", "Checking game files…"},
            {"正在查找游戏目录…", "Looking for game folders…"},
            {"正在读取索引…", "Reading the resource catalog…"},
            {"正在核验并安装所选差分…", "Verifying and installing selected patches…"},
            {"正在核验并恢复所选资源…", "Verifying and restoring selected resources…"},
            {"无法查找游戏目录", "Could not find game folders"},
            {"恢复游戏资源索引失败", "Could not restore the game catalog"},
            {"操作中断", "Operation interrupted"},
            {"后续详情已省略。", "Further details were omitted."},
            {"请先在 Shizuku 中通过无线调试启动服务，再回到这里。", "Start Shizuku using wireless debugging, then return here."},
            {"Shizuku 版本过旧，请使用当前版本。", "This Shizuku version is too old. Install a supported version."},
            {"请在 Shizuku 的应用管理中授权本应用，然后重试。", "Authorize this app in Shizuku, then try again."},
            {"请确认 Shizuku 授权，然后再点一次要执行的按钮。", "Grant the Shizuku permission, then tap the action again."},
            {"Shizuku 未连接，请启动服务后重试。", "Shizuku is disconnected. Start it and try again."},
            {"Shizuku 主服务 Binder 在线", "Shizuku main-service Binder is online"},
            {"Shizuku 主服务 Binder 离线", "Shizuku main-service Binder is offline"},
            {"Shizuku 授权 已通过", "Shizuku permission granted"},
            {"Shizuku 授权 未通过", "Shizuku permission not granted"},
            {"发起 Shizuku 授权请求", "Requesting Shizuku permission"},
            {"等待 Shizuku 子服务绑定 · 超时 20 秒", "Waiting for the Shizuku user service · timeout 20 seconds"},
            {"向 Shizuku 请求启动子服务", "Requesting startup of the Shizuku user service"},
            {"子服务绑定请求已返回，等待连接回调", "Bind request returned; waiting for the user-service callback"},
            {"子服务回调：已连接", "User-service callback: connected"},
            {"子服务回调：已断开", "User-service callback: disconnected"},
            {"子服务回调：绑定已失效", "User-service callback: binding died"},
            {"子服务回调：未提供 Binder", "User-service callback: no Binder returned"},
            {"等待结束时主服务 Binder 在线", "Main-service Binder still online after waiting"},
            {"等待结束时主服务 Binder 离线", "Main-service Binder offline after waiting"},
            {"等待结束时无法查询主服务 Binder", "Could not query the main-service Binder after waiting"},
            {"请求读取游戏资源索引", "Requesting the game resource catalog"},
            {"请求读取资源版本清单", "Requesting the bundle version list"},
            {"版本清单不可用，逐项校验文件", "Version list unavailable. Checking each file individually."},
            {"文件与游戏清单 MD5 一致", "File MD5 matches the game manifest"},
            {"文件与游戏清单 MD5 不同", "File MD5 differs from the game manifest"},
            {"请求读取游戏资源包", "Requesting a game resource bundle"},
            {"游戏文件读取完成", "Finished reading the game file"},
            {"请求写入游戏资源索引", "Writing the game resource catalog"},
            {"请求写入游戏资源包", "Writing a game resource bundle"},
            {"游戏文件写入完成", "Finished writing the game file"}
    };
    private static final String[][] RESOURCE_PREFIXES = {
            {"官方原版，差分待适配 · ", "Original resource, patch pending · "},
            {"底包已更新 · ", "Updated game bundle · "},
            {"资源底包不匹配 · ", "Base resource mismatch · "},
            {"资源读取失败 · ", "Could not read resource · "},
            {"资源处理失败 · ", "Could not process resource · "}
    };
    private static final String[][] FIELD_PREFIXES = {
            {"游戏资源版本 ", "Game resource version "},
            {"实际字节数 ", "Actual bytes "},
            {"清单字节数 ", "Manifest bytes "},
            {"实际 SHA-256 ", "Actual SHA-256 "},
            {"预期底包 SHA-256 ", "Expected base SHA-256 "},
            {"预期已安装 SHA-256 ", "Expected patched SHA-256 "},
            {"实际 MD5 ", "Actual MD5 "},
            {"游戏清单 MD5 ", "Game manifest MD5 "},
            {"补丁底包 MD5 ", "Patch base MD5 "}
    };
    private static final Pattern SERVER = Pattern.compile("Shizuku 服务 API (\\d+) · 补丁 (\\d+) · 模式 (Root|ADB shell|未知)");
    private static final Pattern USER_SERVICE = Pattern.compile("子服务不可用 · 收到连接信号 (true|false) · 已取得子服务接口 (true|false)");
    private static final Pattern EXCEPTION = Pattern.compile("(?:[\\w$]+\\.)+[\\w$]+");

    private DiagnosticReport() {}

    static String message(String text, boolean english) {
        for (String[] pair : MESSAGES) {
            if (text.equals(pair[english ? 0 : 1])) return pair[english ? 1 : 0];
        }
        return text;
    }

    static String render(String raw, boolean english, UnaryOperator<String> englishResource) {
        String[] lines = raw.split("\\n", -1);
        StringBuilder output = new StringBuilder(raw.length());
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) output.append('\n');
            String line = lines[i];
            int timed = line.startsWith("+") ? line.indexOf("ms  ") : -1;
            int start = timed < 0 ? 0 : timed + 4;
            output.append(line, 0, start).append(line(line.substring(start), english, englishResource));
        }
        return output.toString();
    }

    private static String line(String text, boolean english, UnaryOperator<String> englishResource) {
        if (english && text.startsWith("已完成写入 ")) return "Completed writes " + text.substring("已完成写入 ".length());
        if (text.startsWith("操作 ")) {
            return (english ? "Operation " : "操作 ") + message(text.substring("操作 ".length()), english);
        }
        String translated = message(text, english);
        if (!english || !translated.equals(text)) return translated;
        if (text.startsWith("时间（UTC） ")) return "Time (UTC) " + text.substring("时间（UTC） ".length());
        if (text.startsWith("设备 ")) return "Device " + text.substring("设备 ".length());
        if (text.startsWith("Shizuku 应用 ")) {
            String version = text.substring("Shizuku 应用 ".length());
            return "Shizuku app " + (version.equals("未检测到") ? "not detected" : version);
        }
        if (text.startsWith("Shizuku 服务版本读取失败 · ")) {
            return "Could not read the Shizuku service version · " + text.substring("Shizuku 服务版本读取失败 · ".length());
        }
        for (String[] pair : RESOURCE_PREFIXES) {
            if (text.startsWith(pair[0])) return pair[1] + englishResource.apply(text.substring(pair[0].length()));
        }
        for (String[] pair : FIELD_PREFIXES) {
            if (text.startsWith(pair[0])) return pair[1] + text.substring(pair[0].length());
        }
        Matcher server = SERVER.matcher(text);
        if (server.matches()) {
            String mode = server.group(3);
            return "Shizuku service API " + server.group(1) + " · patch " + server.group(2)
                    + " · mode " + (mode.equals("未知") ? "unknown" : mode);
        }
        Matcher userService = USER_SERVICE.matcher(text);
        if (userService.matches()) {
            return "User service unavailable · callback received " + userService.group(1)
                    + " · interface obtained " + userService.group(2);
        }
        int separator = text.indexOf(" · ");
        if (separator >= 0 && EXCEPTION.matcher(text.substring(0, separator)).matches()) {
            int detail = separator + " · ".length();
            return text.substring(0, detail) + UiLanguage.translateError(text.substring(detail));
        }
        return text;
    }
}
