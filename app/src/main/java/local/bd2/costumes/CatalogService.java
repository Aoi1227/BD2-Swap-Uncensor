package local.bd2.costumes;

import android.content.Context;
import android.os.Binder;
import android.os.ParcelFileDescriptor;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;

public final class CatalogService extends ICatalogService.Stub {
    private static final long MAX_BYTES = 100_000_000;
    private final int owner;

    public CatalogService(Context context) { owner = context.getApplicationInfo().uid; }

    private void authorize() {
        if (Binder.getCallingUid() != owner) throw new SecurityException("Unauthorized catalog request");
    }

    private File resolve(GameDirectory directory, String bundlePath) throws IOException {
        if (bundlePath == null) return directory.resource(GameDirectory.CATALOG);
        if (!bundlePath.matches("[a-f0-9]{32}/[a-f0-9]{32}")) throw new IOException("缓存资源路径无效。");
        return directory.resource("UnityCache/Shared/" + bundlePath + "/__data");
    }

    @Override public String[] findGameDirectories() {
        authorize();
        try { return GameDirectorySearch.discover(null); }
        catch (IOException invalid) { return new String[0]; }
    }

    @Override public String[] findHostedDirectories(String host) {
        authorize();
        if (host == null) return new String[0];
        try { return GameDirectorySearch.discover(host); }
        catch (IOException invalid) { return new String[0]; }
    }

    @Override public synchronized String checkWrite(String gameDirectory, long growth) {
        authorize();
        try {
            GameDirectory directory = GameDirectory.parse(gameDirectory);
            requireGameClosed(directory);
            if (growth > 0 && new File(directory.path).getUsableSpace() < growth)
                throw new IOException("ENOSPC");
            return null;
        } catch (IOException failure) { return failure.getMessage(); }
    }

    @Override public synchronized String readFile(String gameDirectory, String bundlePath, ParcelFileDescriptor destination) {
        authorize();
        try (FileOutputStream output = new ParcelFileDescriptor.AutoCloseOutputStream(destination)) {
            GameDirectory directory = GameDirectory.parse(gameDirectory);
            // Only the read API accepts this fixed manifest path. Never use it as a write target.
            File selected = GameDirectory.BUNDLE_LIST.equals(bundlePath)
                    ? directory.resource(GameDirectory.BUNDLE_LIST) : resolve(directory, bundlePath);
            if (!selected.isFile()) throw new IOException("找不到对应的游戏资源文件，请检查资源下载状态和版本。");
            long limit = GameDirectory.BUNDLE_LIST.equals(bundlePath) ? 8_000_000 : MAX_BYTES;
            if (selected.length() > limit) throw new IOException("资源文件大小超出支持范围。");
            try (FileInputStream input = new FileInputStream(selected)) {
                byte[] buffer = new byte[65536];
                for (int read; (read = input.read(buffer)) >= 0;) output.write(buffer, 0, read);
                output.getFD().sync();
            }
            return null;
        } catch (IOException error) { return error.getMessage(); }
    }

    @Override public synchronized String replaceFile(String gameDirectory, String bundlePath,
                                                        ParcelFileDescriptor before, ParcelFileDescriptor after,
                                                        String fromHash, String toHash) {
        authorize();
        try (FileInputStream backup = new ParcelFileDescriptor.AutoCloseInputStream(before);
             FileInputStream replacement = new ParcelFileDescriptor.AutoCloseInputStream(after)) {
            GameDirectory directory = GameDirectory.parse(gameDirectory);
            File selected = resolve(directory, bundlePath);
            long size = selected.length(), newSize = after.getStatSize();
            if (size <= 0 || size > MAX_BYTES || before.getStatSize() != size || newSize <= 0 || newSize > MAX_BYTES) {
                throw new IOException("资源文件大小不匹配。");
            }
            if (!PhoneCatalog.hash(backup).equals(fromHash) || !PhoneCatalog.hash(replacement).equals(toHash)) {
                throw new IOException("备份或替换索引校验失败。");
            }
            if (!PhoneCatalog.hash(selected).equals(fromHash)) throw new IOException("资源文件已有变化，请重试。");
            requireGameClosed(directory);
            try (RandomAccessFile target = new RandomAccessFile(selected, "rw")) {
                try {
                    write(target, replacement, newSize);
                    if (!PhoneCatalog.hash(selected).equals(toHash)) throw new IOException("写入后的校验失败。");
                } catch (IOException failed) {
                    try {
                        write(target, backup, size);
                        if (!PhoneCatalog.hash(selected).equals(fromHash)) throw new IOException("回滚校验失败。");
                    } catch (IOException rollback) {
                        return "写入和自动恢复失败，原始备份仍保存在应用内。";
                    }
                    return "写入失败，已恢复本次操作前的索引。";
                }
            }
            return null;
        } catch (IOException error) { return error.getMessage(); }
    }

    private static void write(RandomAccessFile target, FileInputStream input, long size) throws IOException {
        input.getChannel().position(0);
        target.seek(0);
        byte[] buffer = new byte[65536];
        long total = 0;
        for (int read; (read = input.read(buffer)) >= 0;) {
            total += read;
            if (total > size) throw new IOException("资源索引大小已变。");
            target.write(buffer, 0, read);
        }
        if (total != size) throw new IOException("资源索引写入不完整。");
        target.setLength(size);
        target.getFD().sync();
    }

    private static void requireGameClosed(GameDirectory directory) throws IOException {
        try {
            if (directory.hosted()) {
                requireHostClosed(directory.processes(), GameDirectory.isUuPath(directory.path));
                return;
            }
            for (String name : directory.processes()) {
                Process check = new ProcessBuilder("/system/bin/pidof", name).start();
                if (check.waitFor() != 1) throw new IOException("请从系统设置强行停止游戏后重试。");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException("检查游戏状态时被中断。", interrupted);
        }
    }

    private static void requireHostClosed(String[] names, boolean uu) throws IOException, InterruptedException {
        Process check = new ProcessBuilder("/system/bin/ps", "-A", "-o", "ARGS").redirectErrorStream(true).start();
        try (BufferedReader processes = new BufferedReader(new InputStreamReader(check.getInputStream(), StandardCharsets.UTF_8))) {
            for (String line; (line = processes.readLine()) != null;) {
                String process = line.trim().split("\\s+", 2)[0];
                for (String name : names) {
                    if (process.equals(name) || process.startsWith(name + ":")) {
                        throw new IOException(uu ? "请从系统设置强行停止网易 UU 和游戏后重试。"
                                : "请从系统设置强行停止加速器和游戏后重试。");
                    }
                }
            }
            if (check.waitFor() != 0) throw new IOException(uu ? "无法确认网易 UU 和游戏已停止。"
                    : "无法确认加速器和游戏已停止。");
        } finally {
            check.destroy();
        }
    }

    @Override public void destroy() { System.exit(0); }
}
