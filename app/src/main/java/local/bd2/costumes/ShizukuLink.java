package local.bd2.costumes;

import android.content.ComponentName;
import android.content.Context;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import rikka.shizuku.Shizuku;

final class ShizukuLink {
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Shizuku.UserServiceArgs serviceArgs;
    private final DiagnosticLog diagnostics;
    private final UiLanguage language;
    private volatile ICatalogService service;
    private volatile CountDownLatch ready;
    private volatile RuntimeException failure;
    private boolean bound;

    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            service = ICatalogService.Stub.asInterface(binder);
            diagnostics.event("子服务回调：已连接");
            signal();
        }
        @Override public void onServiceDisconnected(ComponentName name) {
            diagnostics.event("子服务回调：已断开");
            service = null;
            bound = false;
            signal();
        }
        @Override public void onBindingDied(ComponentName name) {
            diagnostics.event("子服务回调：绑定已失效");
        }
        @Override public void onNullBinding(ComponentName name) {
            diagnostics.event("子服务回调：未提供 Binder");
        }
    };

    ShizukuLink(Context context, DiagnosticLog diagnostics, UiLanguage language) {
        this.diagnostics = diagnostics;
        this.language = language;
        serviceArgs = new Shizuku.UserServiceArgs(new ComponentName(context, CatalogService.class))
                .processNameSuffix("catalog").version(3).daemon(false);
    }

    String authorizationMessage() {
        boolean running = Shizuku.pingBinder();
        diagnostics.event("Shizuku 主服务 Binder " + (running ? "在线" : "离线"));
        if (!running) return language.text("请先在 Shizuku 中通过无线调试启动服务，再回到这里。", "Start Shizuku using wireless debugging, then return here.");
        logServerVersion();
        if (Shizuku.isPreV11()) return language.text("Shizuku 版本过旧，请使用当前版本。", "This Shizuku version is too old. Install a supported version.");
        boolean authorized = Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        diagnostics.event("Shizuku 授权 " + (authorized ? "已通过" : "未通过"));
        if (authorized) return null;
        if (Shizuku.shouldShowRequestPermissionRationale()) return language.text("请在 Shizuku 的应用管理中授权本应用，然后重试。", "Authorize this app in Shizuku, then try again.");
        diagnostics.event("发起 Shizuku 授权请求");
        Shizuku.requestPermission(41);
        return language.text("请确认 Shizuku 授权，然后再点一次要执行的按钮。", "Grant the Shizuku permission, then tap the action again.");
    }

    private void logServerVersion() {
        try {
            int uid = Shizuku.getUid();
            diagnostics.event("Shizuku 服务 API " + Shizuku.getVersion()
                    + " · 补丁 " + Shizuku.getServerPatchVersion()
                    + " · 模式 " + (uid == 0 ? "Root" : uid == 2000 ? "ADB shell" : "未知"));
        } catch (RuntimeException unavailable) {
            diagnostics.event("Shizuku 服务版本读取失败 · " + unavailable.getClass().getSimpleName());
        }
    }

    ICatalogService connect() throws Exception {
        ICatalogService existing = service;
        if (existing != null && existing.asBinder().pingBinder()) return existing;
        CountDownLatch latch = new CountDownLatch(1);
        ready = latch;
        failure = null;
        diagnostics.event("等待 Shizuku 子服务绑定 · 超时 20 秒");
        main.post(() -> {
            try {
                diagnostics.event("向 Shizuku 请求启动子服务");
                Shizuku.bindUserService(serviceArgs, connection);
                bound = true;
                diagnostics.event("子服务绑定请求已返回，等待连接回调");
            } catch (RuntimeException error) {
                failure = error;
                signal();
            }
        });
        boolean signalled = latch.await(20, TimeUnit.SECONDS);
        if (failure != null) throw failure;
        ICatalogService result = service;
        if (result == null || !result.asBinder().pingBinder()) {
            diagnostics.event("子服务不可用 · 收到连接信号 " + signalled + " · 已取得子服务接口 " + (result != null));
            try { diagnostics.event("等待结束时主服务 Binder " + (Shizuku.pingBinder() ? "在线" : "离线")); }
            catch (RuntimeException unavailable) { diagnostics.event("等待结束时无法查询主服务 Binder"); }
            throw new IOException("连接 Shizuku 服务超时。请确认服务仍在运行后重试。");
        }
        return result;
    }

    private void signal() {
        CountDownLatch waiting = ready;
        if (waiting != null) waiting.countDown();
    }

    void close() {
        main.post(() -> {
            try {
                if (bound && Shizuku.pingBinder()) Shizuku.unbindUserService(serviceArgs, connection, true);
            } catch (RuntimeException ignored) {
                // The Shizuku server may have stopped after the operation finished.
            } finally {
                bound = false;
                service = null;
            }
        });
    }
}
