package local.bd2.costumes;

import android.content.SharedPreferences;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** JVM test using the Android preferences interfaces without an Android runtime. */
public final class VerifyUiLanguage {
    private static final Map<String, Boolean> data = new HashMap<>();

    private static <T> T fake(Class<T> type) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            switch (method.getName()) {
                case "contains": return data.containsKey(args[0]);
                case "getBoolean": return data.getOrDefault(args[0], (Boolean) args[1]);
                case "edit": return fake(SharedPreferences.Editor.class);
                case "putBoolean": data.put((String) args[0], (Boolean) args[1]); return proxy;
                case "remove": data.remove(args[0]); return proxy;
                case "apply": return null;
                default: throw new AssertionError(method.getName());
            }
        }));
    }

    private static UiLanguage check(String tag, boolean english, UiLanguage.Mode mode) {
        UiLanguage language = new UiLanguage(fake(SharedPreferences.class), Locale.forLanguageTag(tag));
        if (language.english != english || language.mode != mode
                || !language.text("中文", "English").equals(english ? "English" : "中文"))
            throw new AssertionError(tag + " " + mode);
        return language;
    }

    public static void main(String[] args) {
        for (String tag : new String[]{"zh", "zh-CN", "zh-SG", "zh-TW", "zh-HK", "zh-MO",
                "zh-Hans-CN", "zh-Hant-TW", "zh-Hant-HK", "zh-US"})
            check(tag, false, UiLanguage.Mode.SYSTEM);
        for (String tag : new String[]{"en-US", "ja-JP", "ko-KR", "fr-FR", "ar", "th-TH", "de-CN", "und"})
            check(tag, true, UiLanguage.Mode.SYSTEM);
        if (!data.isEmpty()) throw new AssertionError("Automatic choice was persisted");
        data.put("english", false);
        check("ko-KR", false, UiLanguage.Mode.CHINESE).select(UiLanguage.Mode.ENGLISH);
        check("zh-CN", true, UiLanguage.Mode.ENGLISH).select(UiLanguage.Mode.CHINESE);
        check("ja-JP", false, UiLanguage.Mode.CHINESE).select(UiLanguage.Mode.SYSTEM);
        check("zh-Hant", false, UiLanguage.Mode.SYSTEM);
        check("es-ES", true, UiLanguage.Mode.SYSTEM);
        System.out.println("Passed 18 locales, manual settings, upgrade and return to system mode.");
    }
}
