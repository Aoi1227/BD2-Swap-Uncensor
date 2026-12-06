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
    private volatile ICatalogService service;
    private volatile CountDownLatch ready;
    private volatile RuntimeException failure;
    private boolean bound;

    private final ServiceConnection connection = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder binder) {
            service = ICatalogService.Stub.asInterface(binder);
            signal();
        }
        @Override public void onServiceDisconnected(ComponentName name) {
            service = null;
            bound = false;
            signal();
        }
    };

    ShizukuLink(Context context) {
        serviceArgs = new Shizuku.UserServiceArgs(new ComponentName(context, CatalogService.class))
                .processNameSuffix("catalog").version(3).daemon(false);
    }

    static String authorizationMessage() {
        if (!Shizuku.pingBinder()) return "请先在 Shizuku 中通过无线调试启动服务，再回到这里。";
        if (Shizuku.isPreV11()) return "Shizuku 版本过旧，请使用当前版本。";
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) return null;
        if (Shizuku.shouldShowRequestPermissionRationale()) return "请在 Shizuku 的应用管理中授权本应用，然后重试。";
        Shizuku.requestPermission(41);
        return "请确认 Shizuku 授权，然后再点一次要执行的按钮。";
    }

    ICatalogService connect() throws Exception {
        if (service != null && service.asBinder().pingBinder()) return service;
        CountDownLatch latch = new CountDownLatch(1);
        ready = latch;
        failure = null;
        main.post(() -> {
            try {
                Shizuku.bindUserService(serviceArgs, connection);
                bound = true;
            } catch (RuntimeException error) {
                failure = error;
                signal();
            }
        });
        latch.await(20, TimeUnit.SECONDS);
        if (failure != null) throw failure;
        ICatalogService result = service;
        if (result == null || !result.asBinder().pingBinder()) throw new IOException("连接 Shizuku 服务超时。请确认服务仍在运行后重试。");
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
