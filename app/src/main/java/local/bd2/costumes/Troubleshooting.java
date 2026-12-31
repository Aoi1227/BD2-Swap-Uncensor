package local.bd2.costumes;

import java.util.Locale;

/** Ordered by urgency. Only fixed, localized advice is shown, never exception text or paths. */
enum Troubleshooting {
    RECOVERY("写入和自动恢复都失败了", "Write and recovery failed",
            "请先停止操作，保留本应用和备份，不要卸载或清除数据。复制日志反馈，确认恢复方式后再继续。",
            "Stop here. Keep this app and its backups. Do not uninstall or clear data. Share the log and confirm how to recover before continuing."),
    BACKUP("备份缺失或校验失败", "Backup missing or invalid",
            "保留现有备份，确认选择了原来的游戏目录。不要用其他版本的备份覆盖，请复制日志反馈。",
            "Keep existing backups and check that you selected the original game folder. Avoid backups from other versions. Share the log for help."),
    ROLLBACK("写入失败，已自动回退", "Write rolled back",
            "该文件已恢复到写入前的状态。检查剩余空间，完全退出游戏后重新读取手机状态。",
            "The affected file was restored. Check free space, fully close the game and read phone status again."),
    SPACE("存储空间不足", "Not enough storage",
            "请在手机内部存储中腾出空间，再重新读取。处理资源需要临时文件和备份，请保留本应用的数据。",
            "Free up internal storage for temporary files and backups, then read phone status again. Keep this app’s data."),
    VERSION("Shizuku 版本过旧", "Shizuku is too old",
            "请更新到 Shizuku 官方稳定版，重启服务并重新授权。仍不兼容时，可尝试其他受支持的官方版本。",
            "Update to a stable official Shizuku release, restart its service and authorize this app again. If needed, try another supported official release."),
    OFFLINE("Shizuku 服务未连接", "Shizuku disconnected",
            "打开 Shizuku，确认服务正在运行。若服务已停止，请重新启动，再回来点「读取手机状态」。",
            "Open Shizuku and start its service if stopped. Return here and tap Read Phone Status."),
    AUTH("需要 Shizuku 授权", "Shizuku permission needed",
            "在 Shizuku 的应用管理中允许 BD2 Swap & Uncensor，然后返回重试。",
            "Allow BD2 Swap & Uncensor in Shizuku’s authorized apps, then try again."),
    BIND("Shizuku 子服务连接失败", "Shizuku user service failed to connect",
            "重启 Shizuku 服务，确认授权，并检查系统是否限制后台运行。若仍反复超时，可尝试另一个受支持的 Shizuku 官方稳定版。",
            "Restart Shizuku, check authorization and review background restrictions. If timeouts persist, try another supported official stable release of Shizuku."),
    ACCESS("无法访问游戏文件", "Cannot access game files",
            "请检查 Shizuku 授权和手机用户空间。可在「选择游戏目录」中搜索加速器包名。若游戏只存放在无法访问的私有空间，手动输入路径也无法读取。",
            "Check Shizuku access and the Android profile. Search for your booster package under Choose Game Folder. Entering a path cannot grant access to private storage."),
    RUNNING("请先停止游戏", "Stop the game first",
            "等游戏下载完成，再到系统设置中强行停止游戏。使用加速器游戏空间时也要强行停止对应加速器。返回后重新读取手机状态。",
            "Finish downloads, then force-stop the game and the booster hosting it in Android settings. Read phone status again."),
    MISSING("找不到游戏资源", "Game resources not found",
            "确认选择了正在使用的游戏目录。若目录正确，请将游戏画质调至最高，等资源下载完成后退出游戏，再重新读取。",
            "Check the active game folder. If correct, set graphics to the highest quality, finish downloading resources, close the game and read phone status again."),
    UPDATED("游戏资源已更新", "Game resources changed",
            "这些资源的版本与当前补丁不符。请检查本应用更新。若已是最新版，请等待适配，暂时跳过这些项目。",
            "These resources need a different patch version. Check for an app update. If already up to date, skip these items until support is added."),
    ORIGINAL("原版资源暂未适配", "Original resources need a compatible patch",
            "文件符合原版校验，但当前补丁不支持。请检查本应用更新或等待适配，无需反复下载游戏资源。",
            "The files match an original checksum but need a compatible patch. Check for an app update or wait for support. No need to download the same files again."),
    MODIFIED("资源版本相符，文件内容不同", "Resource version matches, file contents differ",
            "请确认游戏画质已调至最高，资源已下载完成。若用过其他 MOD 或旧补丁，请先用原工具恢复对应资源，再退出游戏并重新读取。",
            "Check that graphics are set to the highest quality and downloads are complete. If you used another MOD or older patch, restore the affected files with the original tool. Close the game and read phone status again."),
    UNKNOWN_VERSION("无法确认资源版本", "Resource version unconfirmed",
            "请检查游戏和本应用是否有更新，确认画质为最高且下载完成。若用过其他 MOD，请检查是否修改了同一文件。",
            "Check for game and app updates, use the highest graphics quality and finish downloads. Check whether another MOD changed the same files."),
    CATALOG("游戏索引不匹配", "Game catalog mismatch",
            "游戏更新或其他 MOD 都可能改变索引。请检查本应用更新。若其他工具改过索引，请先用原工具恢复。皮肤反和谐可单独检查。",
            "Game updates or other MODs can change the catalog. Check for app updates. If another tool changed the catalog, restore it with that tool. You can check Uncensor separately."),
    STALE("请重新读取手机状态", "Read phone status again",
            "文件或索引状态已变化。请等下载完成、关闭游戏后重新读取，确认当前状态再操作，不要强行覆盖。",
            "Files or catalog state changed. Finish downloads, close the game and read phone status again. Review the new state before continuing."),
    PATCH("补丁校验失败", "Patch verification failed",
            "请检查本应用更新，确认安装包完整。保留备份，若仍失败请复制日志反馈。",
            "Check for an app update and verify the installation package. Keep your backups and share the log if the problem persists."),
    OTHER("需要进一步排查", "More information needed",
            "请查看报错日志，反馈时附上出错前的操作和游戏版本。发送前请先检查日志内容。",
            "Review the error log before sharing it. Include the steps that led to the error and your game version.");

    final String zhTitle, enTitle, zhBody, enBody;

    Troubleshooting(String zhTitle, String enTitle, String zhBody, String enBody) {
        this.zhTitle = zhTitle;
        this.enTitle = enTitle;
        this.zhBody = zhBody;
        this.enBody = enBody;
    }

    static Troubleshooting classify(String step, Throwable failure) {
        for (int i = 0; failure != null && i < 6; i++, failure = failure.getCause()) {
            if (failure instanceof SecurityException) return ACCESS;
            if ("android.os.DeadObjectException".equals(failure.getClass().getName())) return OFFLINE;
            Troubleshooting found = message(failure.getMessage());
            if (found != OTHER) return found;
        }
        return message(step);
    }

    private static Troubleshooting message(String text) {
        if (text == null) return OTHER;
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.contains("enospc") || lower.contains("no space left on device")) return SPACE;
        if (lower.contains("eacces") || lower.contains("eperm") || lower.contains("permission denied")) return ACCESS;
        if (text.contains("写入和自动恢复失败")) return RECOVERY;
        if (text.contains("写入失败，已恢复")) return ROLLBACK;
        if (text.startsWith("备份") || text.startsWith("差分备份") || text.startsWith("没有找到本应用写入前的备份")) return BACKUP;
        if (text.contains("Shizuku 版本过旧")) return VERSION;
        if (text.contains("Shizuku 未连接") || text.startsWith("请先在 Shizuku")) return OFFLINE;
        if (text.contains("Shizuku 的应用管理")) return AUTH;
        if (text.contains("连接 Shizuku 服务超时") || text.contains("Shizuku 子服务启动失败")) return BIND;
        if (text.contains("强行停止") || text.contains("无法确认网易 UU") || text.contains("无法确认加速器")) return RUNNING;
        if (text.contains("找不到对应的游戏资源文件") || text.equals(GameDirectory.INVALID)) return MISSING;
        if (text.contains("资源索引大小不匹配") || text.contains("资源索引版本不匹配")) return CATALOG;
        if (text.contains("资源文件已有变化") || text.contains("游戏索引已发生其他变化")
                || text.contains("索引已更新") || text.contains("旧版对调")
                || text.startsWith("The game catalog changed") || text.startsWith("Legacy swaps detected")) return STALE;
        if (text.startsWith("差分") || text.contains("成品校验失败") || text.contains("升级前的底包校验失败")
                || text.equals("无法初始化资源规则")) return PATCH;
        if (text.contains("资源文件大小")) return UNKNOWN_VERSION;
        return OTHER;
    }
}
