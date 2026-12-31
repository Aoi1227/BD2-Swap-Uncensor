package local.bd2.costumes;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/** Read-only discovery. Never return an unvalidated host path or follow a link out of storage. */
final class GameDirectorySearch {
    private static final int MAX_RESULTS = 48;
    private final Set<String> results = new LinkedHashSet<>();
    private final long started = System.nanoTime();
    private final boolean focused;
    private int remaining;

    GameDirectorySearch(boolean focused) {
        this.focused = focused;
        remaining = focused ? 4096 : 2400;
    }

    static String[] discover(String scope) throws IOException {
        GameDirectorySearch search = new GameDirectorySearch(scope != null);
        if (scope != null) {
            GameDirectory host = GameDirectory.parse(GameDirectory.searchRoot(scope));
            search.scan(new File(host.volume), host.volume, host.packageName);
        } else {
            search.scan(new File("/sdcard"), "/sdcard", null);
            String[] cards = new File("/storage").list((dir, name) -> name.matches(GameDirectory.CARD));
            if (cards != null) for (String card : cards) {
                String volume = "/storage/" + card;
                search.scan(new File(volume), volume, null);
            }
        }
        return search.paths();
    }

    String[] paths() { return results.toArray(new String[0]); }

    private boolean full() {
        return remaining <= 0 || results.size() >= MAX_RESULTS
                || System.nanoTime() - started > TimeUnit.SECONDS.toNanos(focused ? 9 : 6);
    }

    private static boolean ordinary(File folder) {
        try { return Files.isDirectory(folder.toPath(), LinkOption.NOFOLLOW_LINKS)
                && folder.getCanonicalFile().equals(folder); }
        catch (IOException | SecurityException blocked) { return false; }
    }

    private static boolean hint(String child) {
        String name = child.toLowerCase(Locale.ROOT);
        return name.equals("files") || name.equals("android") || name.equals("data")
                || name.equals("storage") || name.equals("external") || name.equals("sdcard")
                || name.contains("virtual") || name.contains("space") || name.contains("clone")
                || name.contains("plugin") || name.contains("sandbox") || name.contains("game")
                || name.contains("parallel") || name.contains("vbox") || name.contains("multi");
    }

    private void consider(File storage, String candidate) {
        if (full()) return;
        try {
            GameDirectory parsed = GameDirectory.parse(candidate);
            File catalog = parsed.resource(storage, GameDirectory.CATALOG);
            if (catalog.isFile() && catalog.length() > 0 && catalog.canRead()) results.add(parsed.path);
        } catch (IOException | SecurityException unavailable) {
            // An inaccessible or unsupported entry must not hide the other installations.
        }
    }

    private static final class Node {
        final File folder;
        final String path;
        final int depth;
        final boolean container;

        Node(File folder, String path, int depth, boolean container) {
            this.folder = folder;
            this.path = path;
            this.depth = depth;
            this.container = container;
        }
    }

    void scan(File volumeRoot, String volume, String selectedHost) {
        File storage;
        try { storage = volumeRoot.getCanonicalFile(); }
        catch (IOException | SecurityException unavailable) { return; }
        File data = new File(storage, "Android/data");
        String prefix = volume + "/Android/data/";
        // Probe known paths directly, even when Android prevents listing the parent.
        if (selectedHost == null || selectedHost.equals(GameDirectory.GAME))
            consider(storage, prefix + GameDirectory.GAME);
        if (selectedHost == null || selectedHost.equals(GameDirectory.UU_PACKAGE))
            consider(storage, prefix + GameDirectory.UU_PACKAGE + "/virtual/external/0/Android/data/" + GameDirectory.GAME);
        if (selectedHost == null || selectedHost.equals("com.excean.gspace"))
            consider(storage, prefix + "com.excean.gspace/gameplugins/" + GameDirectory.GAME);
        if (!ordinary(data)) return;
        String[] hosts = selectedHost == null
                ? data.list((dir, name) -> GameDirectory.PACKAGE.matcher(name).matches())
                : new String[]{selectedHost};
        if (hosts == null) return;
        Arrays.sort(hosts);
        ArrayDeque<Node> queue = new ArrayDeque<>();
        for (String host : hosts) {
            if (full() || queue.size() >= remaining) break;
            if (GameDirectory.isGamePackage(host)) {
                consider(storage, prefix + host);
                continue;
            }
            queue.add(new Node(new File(data, host), prefix + host, 0, focused));
        }
        while (!queue.isEmpty() && !full()) {
            Node node = queue.removeFirst();
            remaining--;
            if (!ordinary(node.folder)) continue;
            String[] children;
            try { children = node.folder.list(); }
            catch (SecurityException blocked) { continue; }
            if (children == null) continue;
            for (String child : children) {
                if (full()) return;
                if (child.equals(GameDirectory.GAME) ||
                        (node.path.endsWith("/gameplugins") && GameDirectory.isGamePackage(child))) {
                    consider(storage, node.path + "/" + child);
                    continue;
                }
                if (node.depth >= GameDirectory.MAX_DEPTH || queue.size() >= remaining
                        || child.equals("UnityCache") || child.equals("com.unity.addressables")
                        || !GameDirectory.safeSegment(child)) continue;
                if (!node.container && !hint(child)) continue;
                boolean container = node.container || !child.equals("files");
                Node next = new Node(new File(node.folder, child), node.path + "/" + child, node.depth + 1, container);
                // Visit likely container roots before generic app files directories.
                if (container && node.depth == 0) queue.addFirst(next);
                else queue.addLast(next);
            }
        }
    }
}
