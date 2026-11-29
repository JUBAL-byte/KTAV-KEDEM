package app.jubal.ktavkedem;

import android.content.Context;
import android.icu.text.DisplayContext;
import android.icu.text.LocaleDisplayNames;
import android.icu.util.ULocale;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The keyboard's languages, each a separate keyboard as in Gboard, and their names in the phone's
 * language. The names are the standard ones from Unicode's CLDR (built into Android), so a phone in
 * English shows "Phoenician (Qedem)", in Hebrew "פיניקית (קדם)", in Russian "Финикийский (Qedem)".
 */
final class Langs {
    private Langs() {}

    /** In the order the globe key goes through them. */
    static final String[] ALL = {Scripts.PALEO, Scripts.UGARITIC};

    /** ISO 639 codes, for the standard names. */
    static String isoCode(String id) {
        return Scripts.UGARITIC.equals(id) ? "uga" : "phn";
    }

    /** Full name with the keyboard's name, e.g. "Phoenician (Qedem)". */
    static String name(Context c, String id) {
        return base(c, id) + " (" + brand(c) + ")";
    }

    /** The language's standard name in the phone's language, e.g. "Phoenician". */
    static String base(Context c, String id) {
        return base(locale(c), id);
    }

    static String base(Locale locale, String id) {
        String code = isoCode(id);
        try {
            LocaleDisplayNames names = LocaleDisplayNames.getInstance(ULocale.forLocale(locale),
                    DisplayContext.CAPITALIZATION_FOR_UI_LIST_OR_MENU);
            String n = names.languageDisplayName(code);
            if (n != null && !n.isEmpty() && !n.equalsIgnoreCase(code)) return n;
        } catch (RuntimeException ignored) {
            // Fall back to the English name below.
        }
        return Scripts.UGARITIC.equals(id) ? "Ugaritic" : "Phoenician";
    }

    /** The keyboard's own name: "קדם" in Hebrew, "Qedem" in every other language. */
    static String brand(Context c) {
        return isHebrew(c) ? "קדם" : "Qedem";
    }

    static boolean isHebrew(Context c) {
        String l = locale(c).getLanguage();
        return "iw".equals(l) || "he".equals(l);
    }

    /** A letter to show next to the name. */
    static String sample(String id) {
        return Scripts.UGARITIC.equals(id) ? Scripts.cp(0x10380) : Scripts.cp(0x10900);
    }

    static int font(String id) {
        return Scripts.UGARITIC.equals(id) ? Fonts.UGARITIC : Fonts.PALEO;
    }

    /** The languages turned on in the settings, in globe order (never empty). */
    static List<String> enabled(String csv) {
        List<String> out = new ArrayList<>();
        for (String id : ALL) {
            if (csv == null || ("," + csv + ",").contains("," + id + ",")) out.add(id);
        }
        if (out.isEmpty()) out.add(ALL[0]);
        return out;
    }

    static String join(List<String> ids) {
        StringBuilder b = new StringBuilder();
        for (String id : ids) {
            if (b.length() > 0) b.append(',');
            b.append(id);
        }
        return b.toString();
    }

    private static Locale locale(Context c) {
        return c.getResources().getConfiguration().getLocales().get(0);
    }
}
