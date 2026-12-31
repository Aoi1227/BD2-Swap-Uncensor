package local.bd2.costumes;

import android.icu.text.Collator;
import android.icu.util.ULocale;
import java.util.Comparator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Localized text for one card. Its catalog index stays fixed across tabs and languages. */
final class CostumeLabel {
    final int index;
    final String character, original, costume;

    CostumeLabel(int index, CatalogPatch.Group group, JSONObject translations) {
        this.index = index;
        JSONArray names = translations == null ? null : translations.optJSONArray(group.id);
        character = names == null ? group.character : names.optString(0, group.character);
        original = names == null ? group.base : names.optString(1, group.base);
        costume = names == null ? group.costume : names.optString(2, group.costume);
    }

    static void sortForDisplay(List<CostumeLabel> labels, boolean english) {
        Comparator<String> order = english ? String.CASE_INSENSITIVE_ORDER :
                Collator.getInstance(ULocale.forLanguageTag("zh-Hans-u-co-pinyin"))::compare;
        labels.sort(Comparator.comparing((CostumeLabel label) -> label.character, order)
                .thenComparing(label -> label.costume, order)
                .thenComparing(label -> label.original, order));
    }
}
