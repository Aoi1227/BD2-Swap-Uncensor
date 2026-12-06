package local.bd2.costumes;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.widget.Toast;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;

final class UpdateCheck {
    private static final String REPOSITORY = "Aoi1227/BD2-Android-Resource-Swap";
    static final String PROJECT = "https://github.com/" + REPOSITORY;
    private static final String LATEST = PROJECT + "/releases/latest";
    private static final long AUTO_INTERVAL = 12L * 60 * 60 * 1000;
    private final Activity activity;
    private final SharedPreferences preferences;
    private boolean checking;

    UpdateCheck(Activity activity) {
        this.activity = activity;
        preferences = activity.getSharedPreferences("updates", Activity.MODE_PRIVATE);
    }

    String currentVersion() {
        try {
            return activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException missing) {
            throw new IllegalStateException(missing);
        }
    }

    void check(boolean manual) {
        if (checking) {
            if (manual) notifyUser("正在检查版本…");
            return;
        }
        long now = System.currentTimeMillis();
        long last = preferences.getLong("lastAutomaticCheck", 0);
        if (!manual && now >= last && now - last < AUTO_INTERVAL) return;
        if (!manual) preferences.edit().putLong("lastAutomaticCheck", now).apply();
        checking = true;
        new Thread(() -> {
            String tag = null;
            String message = null;
            try {
                tag = latestVersion();
                if (tag == null) message = "GitHub 还没有可读取的正式发布。";
                else if (compare(tag, currentVersion()) <= 0) {
                    tag = null;
                    message = "当前已是最新版本。";
                }
            } catch (Exception failure) {
                tag = null;
                message = "检查更新失败，请稍后重试或打开 GitHub。";
            }
            String release = tag;
            String result = message;
            activity.runOnUiThread(() -> {
                checking = false;
                if (activity.isFinishing() || activity.isDestroyed()) return;
                if (release == null) {
                    if (manual) notifyUser(result);
                    return;
                }
                new AlertDialog.Builder(activity).setTitle("发现新版本 " + release)
                        .setMessage("当前版本 " + currentVersion() + "。可在 GitHub 查看发布说明。")
                        .setNegativeButton("稍后", null)
                        .setPositiveButton("查看发布", (dialog, which) -> {
                            Uri page = Uri.parse(PROJECT).buildUpon().appendPath("releases").appendPath("tag")
                                    .appendPath(release).build();
                            try { activity.startActivity(new Intent(Intent.ACTION_VIEW, page)); }
                            catch (ActivityNotFoundException missing) { notifyUser("没有可打开链接的浏览器。"); }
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
