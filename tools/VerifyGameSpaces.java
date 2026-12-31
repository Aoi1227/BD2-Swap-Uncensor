package local.bd2.costumes;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Stream;

/** Synthetic, offline storage layouts. No phone or real game data required. */
public final class VerifyGameSpaces {
    private static final String GAME = GameDirectory.GAME;
    private static final String PREFIX = "/sdcard/Android/data/";

    private static void check(boolean value) {
        if (!value) throw new AssertionError();
    }

    private static void reject(String path) throws Exception {
        try {
            GameDirectory.parse(path);
            throw new AssertionError("Unexpectedly accepted " + path);
        } catch (IOException expected) { check(GameDirectory.INVALID.equals(expected.getMessage())); }
    }

    private static String add(Path root, String path) throws Exception {
        Path file = root.resolve("Android/data/" + path + "/files/" + GameDirectory.CATALOG);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "test");
        return PREFIX + path + "/files";
    }

    private static Set<String> scan(Path root, String volume, String host) {
        GameDirectorySearch search = new GameDirectorySearch(host != null);
        search.scan(root.toFile(), volume, host);
        Set<String> result = new HashSet<>(Arrays.asList(search.paths()));
        check(result.size() == search.paths().length);
        return result;
    }

    public static void main(String[] args) throws Exception {
        String uu = "Android/data/com.netease.uu/virtual/external/0\\Android/data/" + GAME;
        check(GameDirectory.parse(uu).path.equals(GameDirectory.UU_DEFAULT));
        check(GameDirectory.isUuPath(GameDirectory.parse(uu.replace("/0\\", "/12\\")).path));
        String host = "com.example.booster";
        String other = PREFIX + host + "/virtual/external/12/Android/data/" + GAME + "/files";
        check(!GameDirectory.isUuPath(other));
        check(Arrays.equals(GameDirectory.parse(other).processes(), new String[]{host, GAME}));
        for (String suffix : new String[]{"", "/", "/com.unity.addressables", "/" + GameDirectory.CATALOG,
                "/" + GameDirectory.BUNDLE_LIST, "/UnityCache/Shared/"}) {
            check(GameDirectory.parse(other + suffix).path.equals(other));
        }
        check(GameDirectory.parse("file://" + other).path.equals(other));
        check(GameDirectory.parse(other.replace("/sdcard/", "/storage/self/primary/")).path.equals(other));
        check(GameDirectory.searchRoot(host).equals(PREFIX + host));
        check(GameDirectory.searchRoot(other).equals(PREFIX + host));
        check(GameDirectory.parse(GameDirectory.DEFAULT).path.equals(GameDirectory.DEFAULT));
        check(GameDirectory.parse("/storage/emulated/0/Android/data/com.excean.gspace/gameplugins/" + GAME).hosted());
        for (String invalid : new String[]{other.replace(GAME, "com.other.game"),
                other.replace("external", ".."), other.replace("external", "%2e%2e"),
                other.replace("/external/", "/./"), other + "/../files", other + "/Download",
                other + "/catalog_alpha.json", "content://provider/Android/data/" + GAME,
                "/data/data/" + GAME + "/files", "/sdcard/Download/" + GAME,
                PREFIX + "invalid", PREFIX + host + "/a".repeat(17) + "/" + GAME, null}) reject(invalid);

        Path root = Files.createTempDirectory("bd2-booster-test-");
        try {
            String normal = add(root, GAME);
            String ourplay = add(root, "com.excean.gspace/gameplugins/" + GAME);
            String primary = add(root, "com.netease.uu/virtual/external/0/Android/data/" + GAME);
            String profile = add(root, "com.netease.uu/virtual/external/10/Android/data/" + GAME);
            String generic = add(root, host + "/virtual/external/12/Android/data/" + GAME);
            String nested = add(root, host + "/files/gamebox/用户 2/storage/emulated/0/Android/data/" + GAME);
            String custom = add(root, host + "/vendorData/abc_7/users/5/" + GAME);
            add(root, host + "/files/gamebox/0/com.some.othergame");
            add(root, "another.app/virtual/com.neowizgames.game.browndust2.fake");
            Files.createDirectories(root.resolve("Android/data/" + host + "/virtual/3/" + GAME + "/files"));
            Path blank = root.resolve("Android/data/" + host + "/virtual/4/" + GAME + "/files/" + GameDirectory.CATALOG);
            Files.createDirectories(blank.getParent());
            Files.createFile(blank);
            check(scan(root, "/sdcard", null).equals(Set.of(normal, ourplay, primary, profile, generic, nested)));
            check(scan(root, "/sdcard", host).equals(Set.of(custom, generic, nested)));
            check(scan(root, "/sdcard", "com.missing.host").isEmpty());
            check(scan(root, "/storage/ABC0-012A", host).contains(custom.replace("/sdcard", "/storage/ABC0-012A")));
            try {
                Path outside = root.resolve("unrelated/" + GAME + "/files/" + GameDirectory.CATALOG);
                Files.createDirectories(outside.getParent());
                Files.writeString(outside, "unrelated");
                Path link = root.resolve("Android/data/" + host + "/virtual/escape");
                Files.createSymbolicLink(link, root.resolve("unrelated"));
                check(!scan(root, "/sdcard", host).contains(PREFIX + host + "/virtual/escape/" + GAME + "/files"));
                GameDirectory escaped = GameDirectory.parse(PREFIX + host + "/virtual/escape/" + GAME + "/files");
                try {
                    escaped.resource(root.toFile(), GameDirectory.CATALOG);
                    throw new AssertionError("Manual input followed an external link");
                } catch (IOException denied) { check(GameDirectory.INVALID.equals(denied.getMessage())); }
                System.out.println("Symlink exclusion passed.");
            } catch (UnsupportedOperationException | java.nio.file.FileSystemException unsupported) {
                System.out.println("Symlink creation unavailable in this environment.");
            }
            System.out.println("Passed default, UU, OurPlay, mixed slashes, Unity paths, alternate hosts, multi-profile, scoped discovery, removable storage and invalid paths.");
        } finally {
            try (Stream<Path> entries = Files.walk(root)) {
                for (Path entry : entries.sorted(Comparator.reverseOrder()).toArray(Path[]::new)) Files.delete(entry);
            }
        }
    }
}
