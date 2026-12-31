package local.bd2.costumes;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class GameDirectory {
    static final String GAME = "com.neowizgames.game.browndust2";
    static final String DEFAULT = "/sdcard/Android/data/" + GAME + "/files";
    static final String UU_PACKAGE = "com.netease.uu";
    static final String UU_DEFAULT = "/sdcard/Android/data/" + UU_PACKAGE + "/virtual/external/0/Android/data/" + GAME + "/files";
    static final String CATALOG = "com.unity.addressables/catalog_alpha.json";
    static final String BUNDLE_LIST = "com.unity.addressables/file.json";
    static final String INVALID = "请选择 Android/data 下面的游戏数据目录。";
    static final String CARD = "[A-Fa-f0-9]{4}-[A-Fa-f0-9]{4}";
    static final Pattern PACKAGE = Pattern.compile("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+");
    private static final Pattern ROOT = Pattern.compile("(/sdcard|/storage/(?:emulated/[0-9]+|" + CARD
            + "))/Android/data/(" + PACKAGE.pattern() + ")(/.*)?");
    static final int MAX_DEPTH = 16;
    private static final Pattern SEGMENT = Pattern.compile("[\\p{L}\\p{N}_. @+~-]{1,128}");

    final String path;
    final String volume;
    final String packageName;
    private final String plugin;

    private GameDirectory(String volume, String packageName, String plugin, String path) {
        this.volume = volume;
        this.packageName = packageName;
        this.plugin = plugin;
        this.path = path;
    }

    static boolean safeSegment(String segment) {
        return !segment.equals(".") && !segment.equals("..") && SEGMENT.matcher(segment).matches();
    }

    private static Matcher root(String input) throws IOException {
        if (input == null || input.length() > 2048 || input.indexOf('\0') >= 0) throw new IOException(INVALID);
        String path = input.trim().replace('\\', '/');
        if (path.startsWith("file:///")) path = path.substring(7);
        path = path.replaceAll("/{2,}", "/").replaceFirst("/$", "");
        if (path.startsWith("/Android/data/")) path = "/sdcard" + path;
        if (path.startsWith("Android/data/")) path = "/sdcard/" + path;
        path = path.replaceFirst("^/(?:mnt/sdcard|storage/self/primary)(?=/)", "/sdcard");
        Matcher root = ROOT.matcher(path);
        if (!root.matches()) throw new IOException(INVALID);
        if (root.group(3) != null) {
            String[] segments = root.group(3).substring(1).split("/");
            if (segments.length > MAX_DEPTH + 8) throw new IOException(INVALID);
            for (String segment : segments) if (!safeSegment(segment)) throw new IOException(INVALID);
        }
        return root;
    }

    // A search root cannot itself become a write target. It only narrows discovery to one host.
    static String searchRoot(String input) throws IOException {
        if (input != null && PACKAGE.matcher(input.trim()).matches()) input = "Android/data/" + input.trim();
        Matcher match = root(input);
        return match.group(1) + "/Android/data/" + match.group(2);
    }

    static GameDirectory parse(String input) throws IOException {
        Matcher match = root(input);
        String volume = match.group(1), host = match.group(2);
        String base = volume + "/Android/data/" + host;
        String suffix = match.group(3) == null ? "" : match.group(3);
        // Accept a copied Unity folder or index, but resolve only its fixed files root.
        for (String marker : new String[]{"/com.unity.addressables", "/" + CATALOG, "/" + BUNDLE_LIST,
                "/UnityCache/Shared"}) {
            if (suffix.endsWith("/files" + marker)) {
                suffix = suffix.substring(0, suffix.length() - marker.length());
                break;
            }
        }
        if (suffix.endsWith("/files")) suffix = suffix.substring(0, suffix.length() - 6);
        if (suffix.isEmpty()) return new GameDirectory(volume, host, null, base + "/files");
        String[] parts = suffix.substring(1).split("/");
        if (parts.length > MAX_DEPTH + 1) throw new IOException(INVALID);
        String game = parts[parts.length - 1];
        // Unknown intermediate layouts are accepted only if they end in the actual BD2 package.
        boolean plugin = parts.length == 2 && parts[0].equals("gameplugins") && isGamePackage(game);
        if (!GAME.equals(game) && !plugin) throw new IOException(INVALID);
        return new GameDirectory(volume, host, game, base + suffix + "/files");
    }

    static boolean isUuPath(String path) {
        try {
            GameDirectory directory = parse(path);
            return directory.hosted() && directory.packageName.equals(UU_PACKAGE);
        } catch (IOException invalid) { return false; }
    }

    boolean hosted() { return plugin != null; }

    String[] processes() {
        return hosted() ? new String[]{packageName, plugin} : new String[]{packageName};
    }

    File resource(String relativePath) throws IOException {
        return resource(new File(volume).getCanonicalFile(), relativePath);
    }

    File resource(File storage, String relativePath) throws IOException {
        File file = new File(storage, path.substring(volume.length() + 1) + "/" + relativePath);
        if (!file.equals(file.getCanonicalFile())) throw new IOException(INVALID);
        for (File entry = file; !storage.equals(entry); entry = entry.getParentFile()) {
            if (entry == null || Files.isSymbolicLink(entry.toPath())) throw new IOException(INVALID);
        }
        return file;
    }

    static boolean isGamePackage(String name) {
        return PACKAGE.matcher(name).matches() && name.toLowerCase(Locale.ROOT).contains("browndust2");
    }
}
