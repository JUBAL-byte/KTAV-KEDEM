package app.jubal.ktavkedem;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.icu.text.DisplayContext;
import android.icu.text.LocaleDisplayNames;
import android.icu.util.ULocale;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The keyboard's languages, each its own input method subtype as in other keyboards, and their names in the phone's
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

    /**
     * Names are drawn on every frame (the tabs and the space bar), so they are looked up once per
     * phone language and kept: the lookup in Android's language tables is too slow to repeat.
     */
    private static final java.util.HashMap<String, String> NAMES = new java.util.HashMap<>();

    /** Full name with the keyboard's name, e.g. "Phoenician (Qedem)". */
    static String name(Context c, String id) {
        Locale l = locale(c);
        String key = "full|" + l + "|" + id;
        synchronized (NAMES) {
            String n = NAMES.get(key);
            if (n == null) {
                n = base(c, id) + " (" + brand(c) + ")";
                NAMES.put(key, n);
            }
            return n;
        }
    }

    /** The language's standard name in the phone's language, e.g. "Phoenician". */
    static String base(Context c, String id) {
        Locale l = locale(c);
        String key = l + "|" + id;
        synchronized (NAMES) {
            String n = NAMES.get(key);
            if (n == null) {
                n = base(l, id);
                NAMES.put(key, n);
            }
            return n;
        }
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

    /** Our keyboard's id, as the system knows it ("app.jubal.ktavkedem/.KedemIme"). */
    static String imeId(Context c) {
        return new ComponentName(c, KedemIme.class).flattenToShortString();
    }

    /** Which language a subtype of this keyboard is, or null. */
    static String scriptOf(InputMethodSubtype s) {
        if (s == null) return null;
        String extra = s.getExtraValue();
        if (extra != null && extra.contains("QedemScript=" + Scripts.UGARITIC)) return Scripts.UGARITIC;
        if (extra != null && extra.contains("QedemScript=" + Scripts.PALEO)) return Scripts.PALEO;
        String l = s.getLocale();
        if ("uga".equals(l)) return Scripts.UGARITIC;
        if ("phn".equals(l)) return Scripts.PALEO;
        return null;
    }

    /** This keyboard's subtype for a language. */
    static InputMethodSubtype subtypeFor(Context c, String id) {
        InputMethodInfo info = info(c);
        if (info == null) return null;
        for (int i = 0; i < info.getSubtypeCount(); i++) {
            InputMethodSubtype s = info.getSubtypeAt(i);
            if (id.equals(scriptOf(s))) return s;
        }
        return null;
    }

    /** The languages turned on in the phone's settings (as for any keyboard), in our order. */
    static List<String> enabled(Context c) {
        List<String> on = new ArrayList<>();
        try {
            InputMethodManager imm = (InputMethodManager) c.getSystemService(Context.INPUT_METHOD_SERVICE);
            String id = imeId(c);
            for (InputMethodInfo info : imm.getEnabledInputMethodList()) {
                if (!id.equals(info.getId())) continue;
                for (InputMethodSubtype s : imm.getEnabledInputMethodSubtypeList(info, true)) {
                    String sc = scriptOf(s);
                    if (sc != null && !on.contains(sc)) on.add(sc);
                }
            }
        } catch (RuntimeException ignored) {
            // Shown as "none" below.
        }
        List<String> ordered = new ArrayList<>();
        for (String x : ALL) if (on.contains(x)) ordered.add(x);
        return ordered;
    }

    /**
     * Every language starts out on; the person can turn any of them off in the phone's list.
     * On a phone in Hebrew Android already does this by itself (see res/xml/method.xml). From
     * Android 14 the keyboard may also say so itself, which covers phones in every language.
     */
    static void turnAllOnOnce(Context c) {
        if (Build.VERSION.SDK_INT < 34) return;
        SharedPreferences sp = Prefs.get(c);
        if (sp.getBoolean(Prefs.ALL_LANGS_ON, false)) return;
        try {
            InputMethodManager imm = (InputMethodManager) c.getSystemService(Context.INPUT_METHOD_SERVICE);
            InputMethodInfo info = info(c);
            if (imm == null || info == null) return;
            int[] hashes = new int[info.getSubtypeCount()];
            for (int i = 0; i < hashes.length; i++) hashes[i] = info.getSubtypeAt(i).hashCode();
            imm.setExplicitlyEnabledInputMethodSubtypes(info.getId(), hashes);
            sp.edit().putBoolean(Prefs.ALL_LANGS_ON, true).apply();
        } catch (RuntimeException ignored) {
            // Android's own choice stays; the person can still turn languages on in its list.
        }
    }

    /** This keyboard's entry in Android's list; it only changes when the app is updated (a new process). */
    private static volatile InputMethodInfo cachedInfo;

    static InputMethodInfo info(Context c) {
        InputMethodInfo known = cachedInfo;
        if (known != null) return known;
        try {
            InputMethodManager imm = (InputMethodManager) c.getSystemService(Context.INPUT_METHOD_SERVICE);
            String id = imeId(c);
            for (InputMethodInfo info : imm.getInputMethodList()) {
                if (id.equals(info.getId())) {
                    cachedInfo = info;
                    return info;
                }
            }
        } catch (RuntimeException ignored) {
            // Not found.
        }
        return null;
    }

    private static Locale locale(Context c) {
        return c.getResources().getConfiguration().getLocales().get(0);
    }
}
