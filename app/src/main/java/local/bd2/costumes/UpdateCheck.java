package local.bd2.costumes;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.widget.Toast;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;

final class UpdateCheck {
    static final String REPOSITORY = "Aoi1227/BD2-Swap-Uncensor";
    static final String PROJECT = "https://github.com/" + REPOSITORY;
    private static final String LATEST = PROJECT + "/releases/latest";
    private final Activity activity;
    private final UiLanguage language;
    private boolean checking;

    UpdateCheck(Activity activity, UiLanguage language) {
        this.activity = activity;
        this.language = language;
    }

    String currentVersion() {
        try {
            return activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException missing) {
            throw new IllegalStateException(missing);
        }
    }

    void check(boolean manual) { check(manual, () -> {}); }

    void check(boolean manual, Runnable afterCheck) {
        if (checking) {
            if (manual) notifyUser(language.text("正在检查版本…", "Checking for updates\u2026"));
            return;
        }
        checking = true;
        new Thread(() -> {
            String tag = null;
            String message = null;
            try {
                tag = latestVersion();
                if (tag == null) message = language.text("GitHub 还没有可读取的正式发布。", "There is no stable GitHub release yet.");
                else if (compare(tag, currentVersion()) <= 0) {
                    tag = null;
                    message = language.text("当前已是最新版本。", "You are on the latest version.");
                }
            } catch (Exception failure) {
                tag = null;
                message = language.text("检查更新失败，请稍后重试或打开 GitHub。", "Could not check for updates. Try again later or open GitHub.");
            }
            String release = tag;
            String result = message;
            activity.runOnUiThread(() -> {
                checking = false;
                if (activity.isFinishing() || activity.isDestroyed()) return;
                if (release == null) {
                    if (manual) notifyUser(result);
                    afterCheck.run();
                    return;
                }
                new AlertDialog.Builder(activity).setTitle(language.text("发现新版本 ", "New version: ") + release)
                        .setMessage(language.text("当前版本 ", "Installed version: ") + currentVersion() + language.text("。可在 GitHub 查看发布说明。", ". View the release notes on GitHub."))
                        .setNegativeButton(language.text("稍后", "Later"), null)
                        .setOnDismissListener(dialog -> afterCheck.run())
                        .setPositiveButton(language.text("查看发布", "View Release"), (dialog, which) -> {
                            Uri page = Uri.parse(PROJECT).buildUpon().appendPath("releases").appendPath("tag")
                                    .appendPath(release).build();
                            try { activity.startActivity(new Intent(Intent.ACTION_VIEW, page)); }
                            catch (ActivityNotFoundException missing) { notifyUser(language.text("没有可打开链接的浏览器。", "No browser is available to open the link.")); }
                        })
                        .show();
            });
        }, "bd2-release-check").start();
    }

    private void notifyUser(String message) {
        Toast.makeText(activity, message, Toast.LENGTH_LONG).show();
    }

    private static String latestVersion() throws Exception {
        URL endpoint = new URL(LATEST);
        HttpURLConnection connection = (HttpURLConnection) endpoint.openConnection();
        connection.setConnectTimeout(7000);
        connection.setReadTimeout(7000);
        connection.setInstanceFollowRedirects(false);
        connection.setUseCaches(false);
        connection.setRequestMethod("HEAD");
        try {
            int status = connection.getResponseCode();
            if (status == 404) return null;
            String location = connection.getHeaderField("Location");
            if (status < 300 || status >= 400 || location == null) throw new IOException("HTTP " + status);
            URL destination = new URL(endpoint, location);
            if (!"https".equals(destination.getProtocol()) || !"github.com".equalsIgnoreCase(destination.getHost())) {
                throw new IOException("Unexpected release host");
            }
            String path = destination.getPath();
            String releasePage = "/" + REPOSITORY + "/releases";
            if (releasePage.equals(path) || (releasePage + "/").equals(path)) return null;
            String tagPrefix = releasePage + "/tag/";
            if (!path.startsWith(tagPrefix)) throw new IOException("Unexpected release path");
            return path.substring(tagPrefix.length());
        } finally { connection.disconnect(); }
    }

    static int compare(String left, String right) {
        String[] a = versionParts(left), b = versionParts(right);
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = i < a.length ? Integer.parseInt(a[i]) : 0;
            int y = i < b.length ? Integer.parseInt(b[i]) : 0;
            if (x != y) return Integer.compare(x, y);
        }
        return 0;
    }

    private static String[] versionParts(String version) {
        if (!version.matches("[vV]?\\d{1,9}(?:\\.\\d{1,9}){0,3}")) throw new IllegalArgumentException("Unknown release version");
        return version.replaceFirst("^[vV]", "").split("\\.");
    }
}
