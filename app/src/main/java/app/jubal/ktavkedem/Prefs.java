package app.jubal.ktavkedem;

import android.content.Context;
import android.content.SharedPreferences;

/** The keyboard's settings. Nothing that is typed is ever stored. */
final class Prefs {
    private Prefs() {}

    static final String FILE = "kedem";

    static final String SCRIPT = "script";            // the current language: Scripts.PALEO / Scripts.UGARITIC
    static final String LANGS = "langs";              // the languages turned on, comma separated
    static final String PALEO_HINTS = "paleo_hints";  // show the Hebrew letter on Paleo-Hebrew keys
    static final String UGARITIC_HINTS = "uga_hints"; // "latin" / "hebrew" / "none"
    static final String VIBRATE = "vibrate";
    static final String SOUND = "sound";
    static final String PREVIEW = "preview";          // enlarge the letter while it is pressed
    // "small" / "normal" / "large". Renamed when "normal" became Gboard's own sizes, so an earlier
    // choice (made when "normal" was too low on small phones) does not carry over.
    static final String HEIGHT = "height_v2";
    static final String DYNAMIC = "dynamic";          // wallpaper colours on Android 12+, as Gboard does
    static final String DEMO = "demo";                // set only by the automatic emulator check

    static final String HINTS_LATIN = "latin";
    static final String HINTS_HEBREW = "hebrew";
    static final String HINTS_NONE = "none";

    static SharedPreferences get(Context c) {
        return c.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    static final class Values {
        String script;
        java.util.List<String> langs;
        boolean paleoHints;
        String ugariticHints;
        boolean vibrate;
        boolean sound;
        boolean preview;
        String height;
        boolean dynamic;
        boolean demo;
    }

    static Values load(SharedPreferences p) {
        Values v = new Values();
        v.langs = Langs.enabled(p.getString(LANGS, null));
        String script = p.getString(SCRIPT, v.langs.get(0));
        v.script = v.langs.contains(script) ? script : v.langs.get(0);
        v.paleoHints = p.getBoolean(PALEO_HINTS, true);
        v.ugariticHints = p.getString(UGARITIC_HINTS, HINTS_LATIN);
        v.vibrate = p.getBoolean(VIBRATE, true);
        v.sound = p.getBoolean(SOUND, false);
        v.preview = p.getBoolean(PREVIEW, true);
        v.height = p.getString(HEIGHT, "normal");
        v.dynamic = p.getBoolean(DYNAMIC, true);
        v.demo = p.getBoolean(DEMO, false);
        return v;
    }
}
