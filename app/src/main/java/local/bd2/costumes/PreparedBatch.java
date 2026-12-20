package local.bd2.costumes;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/** Prepares each input and verified output before the first game write. */
final class PreparedBatch implements AutoCloseable {
    static final class Item {
        final int index;
        final String from, to;
        final File input, output;

        Item(int index, String from, String to, File input, File output) {
            this.index = index;
            this.from = from;
            this.to = to;
            this.input = input;
            this.output = output;
        }
    }

    final List<Item> items = new ArrayList<>();
    final File staging;
    long growth;
    int changed, already, problems;

    PreparedBatch(File root) throws IOException {
        staging = new File(root, "batch-staging");
        Files.createDirectories(staging.toPath());
        close();
    }

    void stage(int index, File current, File next, String from, String to) throws IOException {
        File input = new File(staging, index + ".before");
        File output = new File(staging, index + ".after");
        Files.move(current.toPath(), input.toPath());
        Files.move(next.toPath(), output.toPath());
        growth += Math.max(0L, output.length() - input.length());
        items.add(new Item(index, from, to, input, output));
    }

    @Override public void close() {
        File[] children = staging.listFiles();
        if (children != null) for (File child : children) {
            if (child.getName().matches("[0-9]+\\.(before|after)")) child.delete();
        }
    }
}
