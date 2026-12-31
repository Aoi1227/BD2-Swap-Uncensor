package local.bd2.costumes;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import java.util.Locale;

final class UiLanguage {
    enum Mode {
        SYSTEM, CHINESE, ENGLISH;

        boolean usesEnglish(Locale primary) {
            if (this == SYSTEM) return !"zh".equalsIgnoreCase(primary.getLanguage());
            return this == ENGLISH;
        }
    }

    private static final String OVERRIDE = "english";
    private final SharedPreferences preferences;
    final Mode mode;
    final boolean english;

    UiLanguage(Context context) {
        this(context.getSharedPreferences("interface", Context.MODE_PRIVATE),
                Resources.getSystem().getConfiguration().getLocales().get(0));
    }

    UiLanguage(SharedPreferences preferences, Locale primary) {
        this.preferences = preferences;
        // Only a manual choice was saved by earlier versions. Keep that choice on upgrade.
        mode = !preferences.contains(OVERRIDE) ? Mode.SYSTEM
                : preferences.getBoolean(OVERRIDE, false) ? Mode.ENGLISH : Mode.CHINESE;
        english = mode.usesEnglish(primary);
    }

    String text(String chinese, String englishText) {
        return english ? englishText : chinese;
    }

    void select(Mode choice) {
        SharedPreferences.Editor editor = preferences.edit();
        if (choice == Mode.SYSTEM) editor.remove(OVERRIDE);
        else editor.putBoolean(OVERRIDE, choice == Mode.ENGLISH);
        editor.apply();
    }

    String error(String message) {
        return english ? translateError(message) : message;
    }

    static String translateError(String message) {
        if (message == null) return null;
        switch (message) {
            case "游戏资源索引大小不匹配，请使用与补丁对应的资源版本。": return "The catalog size does not match. Use the game resource version supported by this patch.";
            case "资源索引版本不匹配，或含有其他方式改过的条目。没有写入文件。": return "The catalog version is unsupported or contains other changes. No files were written.";
            case "找不到对应的游戏资源文件，请检查资源下载状态和版本。": return "Game resource file missing. Check that the correct game resources are downloaded.";
            case "资源文件大小超出支持范围。": return "The resource file exceeds the supported size.";
            case "资源文件大小不匹配。": return "The resource file size does not match.";
            case "缓存资源路径无效。": return "Invalid resource cache path.";
            case GameDirectory.INVALID: return "Select the game's data folder under Android/data.";
            case "备份或替换索引校验失败。": return "Backup or replacement verification failed.";
            case "资源文件已有变化，请重试。": return "The resource file changed. Please retry.";
            case "请从系统设置强行停止游戏后重试。": return "Force-stop the game in Android settings, then retry.";
            case "请从系统设置强行停止网易 UU 和游戏后重试。": return "Force-stop NetEase UU and the game in Android settings, then retry.";
            case "无法确认网易 UU 和游戏已停止。": return "Could not confirm that NetEase UU and the game have stopped.";
            case "请从系统设置强行停止加速器和游戏后重试。": return "Force-stop the hosting booster and the game in Android settings, then retry.";
            case "无法确认加速器和游戏已停止。": return "Could not confirm that the hosting booster and the game have stopped.";
            case "检查游戏状态时被中断。": return "The game status check was interrupted.";
            case "写入和自动恢复失败，原始备份仍保存在应用内。": return "The write and automatic recovery failed. The original backup is still stored in the app.";
            case "写入失败，已恢复本次操作前的索引。": return "The write failed. The previous catalog was restored.";
            case "没有找到本应用写入前的备份。": return "No pre-write backup was found.";
            case "备份记录损坏。": return "The backup record is damaged.";
            case "游戏索引已发生其他变化，为保留现有资源，恢复已停止。": return "The game catalog has changed. Restore stopped to preserve the current resources.";
            case "备份校验失败。": return "Backup verification failed.";
            case "差分备份校验失败。": return "Resource backup verification failed.";
            case "差分包头无效。": return "Invalid patch header.";
            case "差分指令超出资源范围。": return "A patch instruction exceeds the resource bounds.";
            case "差分输出长度不匹配。": return "The patched file size does not match.";
            case "升级前的底包校验失败": return "The base resource failed verification before the upgrade.";
            case "缺少官方底包，已跳过": return "Skipped because the original resource is missing.";
            case "资源版本不符，已跳过": return "Skipped because the resource version does not match.";
            case "成品校验失败": return "The patched file failed verification.";
            case "连接 Shizuku 服务超时。请确认服务仍在运行后重试。": return "Timed out connecting to the Shizuku user service. Make sure Shizuku is running and try again.";
            case "Shizuku 子服务启动失败。": return "The Shizuku user service failed to start.";
            case "Shizuku 未连接，请启动服务后重试。": return "Shizuku is disconnected. Start it and try again.";
            default: return message;
        }
    }
}
