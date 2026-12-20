package local.bd2.costumes;

import java.io.DataInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.util.Arrays;
import java.util.zip.GZIPInputStream;

final class BundleDelta {
    private static final int MAX = 100_000_000;

    static void apply(InputStream payload, File source, File destination) throws IOException {
        apply(payload, source, destination, bytes -> {});
    }

    interface CheckSpace { void require(long bytes) throws IOException; }

    static void apply(InputStream payload, File source, File destination, CheckSpace space) throws IOException {
        try (DataInputStream patch = new DataInputStream(new GZIPInputStream(payload));
             RandomAccessFile old = new RandomAccessFile(source, "r");
             FileOutputStream out = new FileOutputStream(destination)) {
            int finalSize = patch.readInt(), count = patch.readInt(), diffSize = patch.readInt(), extraSize = patch.readInt();
            if (finalSize < 1 || finalSize > MAX || count < 1 || count > 1_000_000 || diffSize < 0 || extraSize < 0
                    || (long) diffSize + extraSize != finalSize) throw new IOException("差分包头无效。");
            space.require(finalSize);
            int[] commands = new int[3 * count];
            for (int i = 0; i < commands.length; i++) commands[i] = patch.readInt();
            byte[] difference = new byte[diffSize];
            patch.readFully(difference);
            long oldPosition = 0, oldSize = old.length(), produced = 0;
            int deltaOffset = 0;
            byte[] buffer = new byte[65536];
            for (int i = 0; i < commands.length; i += 3) {
                int add = commands[i], insert = commands[i+1];
                if (add < 0 || insert < 0 || (long)deltaOffset + add > diffSize || produced + add + insert > finalSize) {
                    throw new IOException("差分指令超出资源范围。");
                }
                for (int copied = 0; copied < add;) {
                    int chunk = Math.min(add - copied, buffer.length);
                    long start = oldPosition + copied;
                    int first = (int)Math.max(0, Math.min(chunk, -start));
                    int end = (int)Math.max(first, Math.min(chunk, oldSize - start));
                    Arrays.fill(buffer, 0, chunk, (byte)0);
                    if (end > first) {
                        old.seek(start + first);
                        old.readFully(buffer, first, end - first);
                    }
                    for (int j = 0; j < chunk; j++) buffer[j] += difference[deltaOffset + j];
                    out.write(buffer, 0, chunk);
                    copied += chunk;
                    deltaOffset += chunk;
                }
                for (int copied = 0; copied < insert;) {
                    int chunk = Math.min(insert - copied, buffer.length);
                    patch.readFully(buffer, 0, chunk);
                    out.write(buffer, 0, chunk);
                    copied += chunk;
                }
                oldPosition += (long)add + commands[i+2];
                produced += (long)add + insert;
            }
            if (deltaOffset != diffSize || produced != finalSize || patch.read() != -1) {
                throw new IOException("差分输出长度不匹配。");
            }
        }
    }
}
