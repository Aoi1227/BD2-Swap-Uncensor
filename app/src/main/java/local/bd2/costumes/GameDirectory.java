package local.bd2.costumes;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class GameDirectory {
    static final String GAME = "com.neowizgames.game.browndust2";
    static final String DEFAULT = "/sdcard/Android/data/" + GAME + "/files";
    private static final String UU_PACKAGE = "com.netease.uu";
    private static final String UU_EXTERNAL = "/Android/data/" + UU_PACKAGE + "/virtual/external/";
    static final String UU_DEFAULT = "/sdcard" + UU_EXTERNAL + "0/Android/data/" + GAME + "/files";
    static final String CATALOG = "com.unity.addressables/catalog_alpha.json";
    static final String BUNDLE_LIST = "com.unity.addressables/file.json";
    static final String INVALID = "请选择 Android/data 下面的游戏数据目录。";
    private static final String PACKAGE = "[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+";
    private static final String CARD = "[A-Fa-f0-9]{4}-[A-Fa-f0-9]{4}";
    private static final String VOLUME = "(/sdcard|/storage/(?:emulated/[0-9]+|" + CARD + "))";
    private static final String UU_PROFILE = "[0-9]{1,9}";
    private static final Pattern PATH = Pattern.compile(VOLUME + "/Android/data/(" + PACKAGE
            + ")(?:/gameplugins/(" + PACKAGE + "))?(?:/files)?/?");
    private static final Pattern UU_PATH = Pattern.compile(VOLUME + Pattern.quote(UU_EXTERNAL)
            + "(" + UU_PROFILE + ")/Android/data/" + Pattern.quote(GAME) + "(?:/files)?/?");

    final String path;
    private final String volume;
    private final String packageName;
    private final String plugin;

    private GameDirectory(String volume, String packageName, String plugin) {
        this(volume, packageName, plugin, "/gameplugins/");
    }

    private GameDirectory(String volume, String packageName, String plugin, String pluginDirectory) {
        this.volume = volume;
        this.packageName = packageName;
        this.plugin = plugin;
        path = volume + "/Android/data/" + packageName
                + (plugin == null ? "" : pluginDirectory + plugin) + "/files";
    }

    static GameDirectory parse(String input) throws IOException {
        String path = input.trim().replace('\\', '/');
        if (path.startsWith("Android/data/")) path = "/sdcard/" + path;
        path = path.replaceFirst("^/(?:mnt/sdcard|storage/self/primary)(?=/)", "/sdcard");
        Matcher uu = UU_PATH.matcher(path);
        if (uu.matches()) return uuDirectory(uu.group(1), uu.group(2));
        Matcher match = PATH.matcher(path);
        if (!match.matches()) throw new IOException(INVALID);
        return new GameDirectory(match.group(1), match.group(2), match.group(3));
    }

    private static GameDirectory uuDirectory(String volume, String profile) {
        return new GameDirectory(volume, UU_PACKAGE, GAME, "/virtual/external/" + profile + "/Android/data/");
    }

    static boolean isUuPath(String path) { return UU_PATH.matcher(path).matches(); }

    String[] processes() {
        return plugin == null ? new String[]{packageName} : new String[]{packageName, plugin};
    }

    File resource(String relativePath) throws IOException {
        File storage = new File(volume).getCanonicalFile();
        File file = new File(storage, path.substring(volume.length() + 1) + "/" + relativePath);
        if (!file.equals(file.getCanonicalFile())) throw new IOException(INVALID);
        return file;
    }

    static String[] discover() {
        Set<String> paths = new LinkedHashSet<>();
        addIfReadable(new GameDirectory("/sdcard", GAME, null), paths);
        addIfReadable(new GameDirectory("/sdcard", "com.excean.gspace", GAME), paths);
        discoverOn("/sdcard", paths);
        String[] volumes = new File("/storage").list((dir, name) -> name.matches(CARD));
        if (volumes != null) for (String volume : volumes) discoverOn("/storage/" + volume, paths);
        return paths.toArray(new String[0]);
    }

    private static void discoverOn(String volume, Set<String> paths) {
        addIfReadable(uuDirectory(volume, "0"), paths);
        String[] profiles = new File(volume + UU_EXTERNAL).list((dir, name) -> name.matches(UU_PROFILE));
        if (profiles != null) for (String profile : profiles) addIfReadable(uuDirectory(volume, profile), paths);
        File data = new File(volume, "Android/data");
        String[] packages = data.list((dir, name) -> name.matches(PACKAGE));
        if (packages == null) return;
        for (String name : packages) {
            if (isGamePackage(name)) addIfReadable(new GameDirectory(volume, name, null), paths);
            File plugins = new File(data, name + "/gameplugins");
            String[] games = plugins.list((dir, game) -> game.matches(PACKAGE) && isGamePackage(game));
            if (games != null) for (String game : games) addIfReadable(new GameDirectory(volume, name, game), paths);
        }
    }

    private static boolean isGamePackage(String name) {
        return name.toLowerCase(Locale.ROOT).contains("browndust2");
    }

    private static void addIfReadable(GameDirectory directory, Set<String> paths) {
        try {
            File catalog = directory.resource(CATALOG);
            if (catalog.isFile() && catalog.canRead()) paths.add(directory.path);
        } catch (IOException ignored) {
            // Skip entries outside the selected storage layout.
        }
    }
}
