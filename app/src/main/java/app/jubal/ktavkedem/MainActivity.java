package app.jubal.ktavkedem;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.res.Configuration;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Setup (turn the keyboard on and pick it), a place to try it, the letter tables and settings. */
public final class MainActivity extends Activity {

    private SharedPreferences sp;
    private float dp;
    private boolean night;
    private int cBg, cCard, cText, cMuted, cAccent, cAccentText, cField;

    private ScrollView scroll;
    private LinearLayout tryCard;
    private EditText tryField;
    private TextView enabledStatus;
    private TextView selectedStatus;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        sp = Prefs.get(this);
        dp = getResources().getDisplayMetrics().density;
        night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        if (night) {
            cBg = 0xFF191C1E; cCard = 0xFF2E3133; cText = 0xFFF0F0F3; cMuted = 0xFFAAADB0;
            cAccent = 0xFF8ECDF5; cAccentText = 0xFF191C1E; cField = 0xFF191C1E;
        } else {
            cBg = 0xFFF0F0F3; cCard = 0xFFFFFFFF; cText = 0xFF191C1E; cMuted = 0xFF5D6064;
            cAccent = 0xFF00668A; cAccentText = 0xFFFFFFFF; cField = 0xFFF0F0F3;
        }
        styleSystemBars();

        scroll = new ScrollView(this);
        scroll.setBackgroundColor(cBg);
        scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(px(16), px(20), px(16), px(28));
        scroll.addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);

        buildHeader(root);
        buildSetup(root);
        buildHowTo(root);
        buildDisplayCheck(root);
        buildTables(root);
        buildNumbers(root);
        buildSettings(root);
        buildAbout(root);

        handleDemo(getIntent());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleDemo(intent);
    }

    @Override protected void onResume() {
        super.onResume();
        refreshStatus();
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) refreshStatus();
    }

    // ---------------------------------------------------------------- sections

    private void buildHeader(LinearLayout root) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView mark = new TextView(this);
        mark.setText(Scripts.cp(0x10900));
        mark.setTypeface(Fonts.get(this, Fonts.PALEO));
        mark.setTextSize(TypedValue.COMPLEX_UNIT_SP, 30);
        mark.setTextColor(0xFF1F5F82);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(rounded(0xFFFFFFFF, 12));
        mark.setElevation(px(2));
        row.addView(mark, new LinearLayout.LayoutParams(px(52), px(52)));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(px(12), 0, px(12), 0);
        TextView title = text("Qedem", 26, cText, true);
        titles.addView(title);
        titles.addView(text("מקלדת לכתבים עתיקים: " + P() + ", " + U(), 14, cMuted, false));
        row.addView(titles);
        root.addView(row, margins(0, 0, 0, 14));
    }

    private void buildSetup(LinearLayout root) {
        LinearLayout card = card(root);
        card.addView(heading("הפעלה – פעם אחת"));

        card.addView(text("1. להפעיל את המקלדת", 16, cText, true));
        card.addView(text("בחלון שייפתח, מפעילים את \"Qedem\".", 14, cMuted, false));
        card.addView(text("אנדרואיד יציג אזהרה שמקלדת יכולה לאסוף את מה שמקלידים. זו אזהרה קבועה לכל מקלדת. "
                + "ל\"Qedem\" אין בכלל הרשאת אינטרנט, כך שהיא לא יכולה לשלוח שום דבר החוצה.", 13, cMuted, false), margins(0, 4, 0, 6));
        card.addView(button("פתיחת הגדרות המקלדות", v -> openSafely(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))));
        enabledStatus = text("", 14, cText, false);
        card.addView(enabledStatus, margins(0, 6, 0, 14));

        card.addView(text("2. לבחור בה", 16, cText, true));
        card.addView(text("בחלון שייפתח, בוחרים \"Qedem\". חוזרים למקלדת הרגילה בכל רגע עם מקש הגלובוס שבמקלדת.", 14, cMuted, false));
        card.addView(button("בחירת מקלדת", v -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showInputMethodPicker();
        }), margins(0, 6, 0, 0));
        selectedStatus = text("", 14, cText, false);
        card.addView(selectedStatus, margins(0, 6, 0, 14));

        card.addView(text("3. לנסות כאן", 16, cText, true));
        tryField = new EditText(this);
        tryField.setHint("לוחצים כאן ומקלידים…");
        tryField.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        tryField.setTextColor(cText);
        tryField.setHintTextColor(cMuted);
        tryField.setMinLines(2);
        tryField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        tryField.setBackground(rounded(cField, 10));
        tryField.setPadding(px(12), px(10), px(12), px(10));
        card.addView(tryField, margins(0, 8, 0, 0));
        tryCard = card;
    }

    private void buildHowTo(LinearLayout root) {
        LinearLayout card = card(root);
        card.addView(heading("איך משתמשים"));
        String sep1 = Scripts.cp(Scripts.PALEO_WORD_SEPARATOR);
        String sep2 = Scripts.cp(Scripts.UGARITIC_WORD_DIVIDER);
        String[] lines = {
            "כל שפה היא מקלדת נפרדת, כמו ב-Gboard: " + P() + " ו" + U() + ". המראה, והמעבר בין בהיר לכהה, כמו ב-Gboard.",
            P() + " מסודרת כמו המקלדת העברית, בלי האותיות הסופיות (ך ם ן ף ץ), כי בכתב הפיניקי אין סופיות.",
            U() + " מסודרת לפי סדר האלף-בית האוגריתי (ʾa b g ḫ d…): 11 אותיות בשורה הראשונה והשנייה ו-8 בשלישית.",
            "המקש " + sep1 + " / " + sep2 + " הוא מפריד מילים, כמו בכתובות העתיקות.",
            LTR("?123") + " – מספרים כמו שכתבו אותם: בפיניקית הספרות הכנעניות (קווים ל-1 עד 9, וסימנים ל-10, 20, 100). "
                    + "באוגריתית מספרי היתדות שבתעודות המנהל, ובמקש " + Scripts.UGARITIC_NUMBER_WORDS[0]
                    + " מילות המספר, כי כך כתבו בדרך כלל מספרים (ʾaḥd = 1, ṯn = 2…).",
            LTR("=\\<") + " – הספרות הרגילות וסימנים נוספים.",
            "הגלובוס – כמו ב-Gboard: מעבר לשפה הבאה, ואחרי האחרונה למקלדת הבאה. לחיצה ארוכה על הגלובוס, או נגיעה בשם השפה בפס העליון, פותחת את רשימת השפות.",
            "לחיצה ארוכה על הרווח – בחירת מקלדת אחרת. ארבעת הריבועים בפס העליון פותחים את המסך הזה, והחץ למטה מסתיר את המקלדת.",
            "שמות השפות מוצגים בשפת הטלפון, בשמות התקניים: בטלפון באנגלית למשל " + LTR("Phoenician (Qedem)") + ".",
        };
        for (String l : lines) {
            TextView t = text("•  " + l, 14, cText, false);
            if (l.contains(sep1) || l.contains(Scripts.UGARITIC_NUMBER_WORDS[0])) {
                t.setText(withFonts("•  " + l));
            }
            card.addView(t, margins(0, 3, 0, 3));
        }
    }

    private void buildDisplayCheck(LinearLayout root) {
        LinearLayout card = card(root);
        card.addView(heading("בדיקת תצוגה"));
        String paleo = Scripts.cp(0x10914) + Scripts.cp(0x1090B) + Scripts.cp(0x10905) + Scripts.cp(0x1090C);
        String ugaritic = Scripts.cp(0x1038C) + Scripts.cp(0x1038D) + Scripts.cp(0x1038E);
        card.addView(text("כך ייראה \"שלום\" בגופן של הטלפון שלך (כמו בווצאפ):", 14, cMuted, false));
        TextView sample = text(paleo + "      " + ugaritic, 30, cText, false);
        sample.setTypeface(Typeface.DEFAULT);
        sample.setGravity(Gravity.CENTER);
        card.addView(sample, margins(0, 6, 0, 6));

        Paint p = new Paint();
        p.setTypeface(Typeface.DEFAULT);
        boolean paleoOk = p.hasGlyph(Scripts.cp(0x10900));
        boolean ugariticOk = p.hasGlyph(Scripts.cp(0x10380));
        card.addView(text(status(paleoOk, "פיניקית מוצגת בטלפון הזה", "בטלפון הזה חסר גופן לפיניקית"), 14, cText, false));
        card.addView(text(status(ugariticOk, "אוגריתית מוצגת בטלפון הזה", "בטלפון הזה חסר גופן לאוגריתית"), 14, cText, false));
        boolean wedgesOk = p.hasGlyph(Scripts.cp(Scripts.WEDGE_UNITS[0]));
        card.addView(text(status(wedgesOk, "מספרי היתדות מוצגים בטלפון הזה", "בטלפון הזה חסר גופן למספרי היתדות"), 14, cText, false));
        card.addView(text("מי שמקבל את ההודעה רואה אותה לפי הגופנים במכשיר שלו. ברוב מכשירי האנדרואיד ובמחשבי Windows זה מוצג; "
                + "אם חבר רואה ריבועים, החסר אצלו, וההודעה עצמה נשלחה נכון.", 13, cMuted, false), margins(0, 8, 0, 0));
    }

    private void buildTables(LinearLayout root) {
        LinearLayout card = card(root);
        card.addView(heading(P() + " – לוח האותיות"));
        int cols = 6;
        LinearLayout row = null;
        for (int i = 0; i < Scripts.HEBREW_ALEFBET.length(); i++) {
            if (i % cols == 0) {
                row = gridRow(false);
                card.addView(row);
            }
            row.addView(cell(Scripts.cp(Scripts.PALEO_FIRST + i), Fonts.PALEO,
                    String.valueOf(Scripts.HEBREW_ALEFBET.charAt(i)), null));
        }
        padRow(row, Scripts.HEBREW_ALEFBET.length(), cols);

        LinearLayout card2 = card(root);
        card2.addView(heading(U() + " – לוח האותיות"));
        card2.addView(text("בסדר האלף-בית האוגריתי, משמאל לימין. ליד כל אות: תעתיק לטיני והצליל באותיות עבריות "
                + "(גרש = צליל שאבד בעברית, כמו בערבית). בשורה השלישית: האות שבאה במקומו בעברית.", 13, cMuted, false), margins(0, 0, 0, 6));
        cols = 5;
        row = null;
        for (int i = 0; i < Scripts.UGARITIC_COUNT; i++) {
            if (i % cols == 0) {
                row = gridRow(true);
                card2.addView(row);
            }
            String cognate = Scripts.UGARITIC_COGNATE[i];
            row.addView(cell(Scripts.cp(Scripts.UGARITIC_FIRST + i), Fonts.UGARITIC,
                    Scripts.UGARITIC_LATIN[i] + "  " + Scripts.UGARITIC_HEBREW[i],
                    cognate == null ? null : "בעברית: " + cognate));
        }
    }

    private void buildNumbers(LinearLayout root) {
        LinearLayout card = card(root);
        card.addView(heading("מספרים"));
        card.addView(text(P() + " – ספרות כנעניות (נכתבות מימין לשמאל, הגדול קודם: 35 = 20, 10, 5)", 14, cText, true), margins(0, 0, 0, 4));
        String[] values = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "20", "100"};
        LinearLayout row = null;
        for (int i = 0; i < 12; i++) {
            if (i % 6 == 0) {
                row = gridRow(false);
                card.addView(row);
            }
            String g = i < 9 ? Scripts.PALEO_UNITS[i] : i == 9 ? Scripts.PALEO_TEN : i == 10 ? Scripts.PALEO_TWENTY : Scripts.PALEO_HUNDRED;
            row.addView(cell(g, Fonts.PALEO, values[i], null));
        }

        card.addView(text(U() + " – מילות המספר", 14, cText, true), margins(0, 12, 0, 4));
        row = null;
        for (int i = 0; i < Scripts.UGARITIC_NUMBER_WORDS.length; i++) {
            if (i % 4 == 0) {
                row = gridRow(true);
                card.addView(row);
            }
            row.addView(cell(Scripts.UGARITIC_NUMBER_WORDS[i], Fonts.UGARITIC, Scripts.UGARITIC_NUMBER_VALUES[i], null, 17));
        }
        padRow(row, Scripts.UGARITIC_NUMBER_WORDS.length, 4);

        card.addView(text(U() + " – מספרי היתדות (בתעודות מנהל)", 14, cText, true), margins(0, 12, 0, 4));
        row = null;
        for (int i = 0; i < 14; i++) {
            if (i % 7 == 0) {
                row = gridRow(true);
                card.addView(row);
            }
            boolean unit = i < 9;
            String g = Scripts.cp(unit ? Scripts.WEDGE_UNITS[i] : Scripts.WEDGE_TENS[i - 9]);
            row.addView(cell(g, Fonts.CUNEIFORM, unit ? String.valueOf(i + 1) : String.valueOf((i - 8) * 10), null));
        }
    }

    private void buildSettings(LinearLayout root) {
        LinearLayout card = card(root);
        card.addView(heading("הגדרות"));

        card.addView(text("שפות", 15, cText, true), margins(0, 0, 0, 2));
        card.addView(text("כל שפה מסומנת היא מקלדת נפרדת; הגלובוס עובר ביניהן.", 13, cMuted, false));
        List<CheckBox> boxes = new ArrayList<>();
        List<String> on = Langs.enabled(sp.getString(Prefs.LANGS, null));
        for (String id : Langs.ALL) {
            CheckBox b = new CheckBox(this);
            b.setText(Langs.name(this, id));
            b.setTextColor(cText);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            b.setChecked(on.contains(id));
            b.setTag(id);
            boxes.add(b);
            card.addView(b);
        }
        for (CheckBox b : boxes) {
            b.setOnCheckedChangeListener((btn, checked) -> {
                List<String> ids = new ArrayList<>();
                for (CheckBox x : boxes) if (x.isChecked()) ids.add((String) x.getTag());
                if (ids.isEmpty()) {
                    // At least one language has to stay on.
                    btn.setChecked(true);
                    return;
                }
                sp.edit().putString(Prefs.LANGS, Langs.join(ids)).apply();
            });
        }

        card.addView(toggle("להציג את האות העברית על מקשי הפיניקית", Prefs.PALEO_HINTS, true), margins(0, 12, 0, 0));

        card.addView(text("מה להציג בפינת מקשי האוגריתית", 15, cText, true), margins(0, 12, 0, 2));
        card.addView(choice(Prefs.UGARITIC_HINTS, Prefs.HINTS_LATIN,
                new String[]{"תעתיק לטיני (ʾa, b, g, ḫ…)", "הצליל באותיות עבריות (אַ, ב, ג, ח׳…)", "כלום"},
                new String[]{Prefs.HINTS_LATIN, Prefs.HINTS_HEBREW, Prefs.HINTS_NONE}));

        card.addView(text("גובה המקלדת", 15, cText, true), margins(0, 12, 0, 2));
        card.addView(choice(Prefs.HEIGHT, "normal",
                new String[]{"אוטומטי – באותן מידות כמו Gboard בטלפון הזה (מומלץ)", "נמוך יותר", "גבוה יותר"},
                new String[]{"normal", "small", "large"}));

        if (Build.VERSION.SDK_INT >= 31) {
            card.addView(toggle("צבעים לפי הטפט (כמו Gboard)", Prefs.DYNAMIC, true), margins(0, 12, 0, 0));
        }
        card.addView(toggle("רטט בלחיצה", Prefs.VIBRATE, true), margins(0, 12, 0, 0));
        card.addView(toggle("צליל בלחיצה", Prefs.SOUND, false));
        card.addView(toggle("הגדלת האות בזמן הלחיצה", Prefs.PREVIEW, true));
    }

    private void buildAbout(LinearLayout root) {
        LinearLayout card = card(root);
        card.addView(heading("אודות"));
        card.addView(text("המקלדת לא שומרת את מה שמקלידים ואין לה הרשאת אינטרנט.", 13, cMuted, false));
        card.addView(text("גופנים: Noto Sans Phoenician, Noto Sans Ugaritic ו-Noto Sans Cuneiform, ברישיון SIL Open Font License 1.1.", 13, cMuted, false), margins(0, 4, 0, 0));
        card.addView(text("גרסה " + versionName(), 13, cMuted, false), margins(0, 4, 0, 0));
    }

    // ---------------------------------------------------------------- status

    private void refreshStatus() {
        if (enabledStatus == null) return;
        boolean enabled = false;
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            for (InputMethodInfo info : imm.getEnabledInputMethodList()) {
                if (getPackageName().equals(info.getPackageName())) enabled = true;
            }
        }
        String current = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        boolean selected = current != null && current.startsWith(getPackageName() + "/");
        enabledStatus.setText(enabled ? "✅ המקלדת מופעלת" : "⬜ עוד לא מופעלת");
        selectedStatus.setText(selected ? "✅ זו המקלדת שנבחרה" : "⬜ עוד לא נבחרה");
    }

    /** "פיניקית (קדם)" — the language names, standard and in the phone's language. */
    private String P() {
        return Langs.name(this, Scripts.PALEO);
    }

    private String U() {
        return Langs.name(this, Scripts.UGARITIC);
    }

    /** Keeps a left-to-right snippet such as "?123" in order inside Hebrew text. */
    private static String LTR(String s) {
        return "\u2066" + s + "\u2069";
    }

    private static String status(boolean ok, String good, String bad) {
        return ok ? "✅ " + good : "⚠️ " + bad + " – אצלך יופיעו ריבועים, אבל ההודעות יישלחו כרגיל";
    }

    /** Used only by the automatic emulator check: focus the try field and pick a script. */
    private void handleDemo(Intent intent) {
        if (intent == null || !intent.getBooleanExtra("demo", false)) return;
        SharedPreferences.Editor e = sp.edit().putBoolean(Prefs.DEMO, true);
        String script = intent.getStringExtra("script");
        if (script != null) e.putString(Prefs.SCRIPT, script);
        String langs = intent.getStringExtra("langs");
        if (langs != null) e.putString(Prefs.LANGS, langs);
        if (intent.hasExtra("dynamic")) e.putBoolean(Prefs.DYNAMIC, intent.getBooleanExtra("dynamic", true));
        e.apply();
        for (String tag : new String[]{"en", "he", "ru", "ar", "de", "fr", "es"}) {
            java.util.Locale l = java.util.Locale.forLanguageTag(tag);
            android.util.Log.i("KedemNames", tag + ": " + Langs.base(l, Scripts.PALEO) + " | " + Langs.base(l, Scripts.UGARITIC));
        }
        android.util.Log.i("KedemNames", "phone: " + Langs.name(this, Scripts.PALEO) + " | " + Langs.name(this, Scripts.UGARITIC));
        tryField.postDelayed(() -> {
            scroll.scrollTo(0, Math.max(0, tryCard.getTop() + tryField.getTop() - px(60)));
            tryField.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(tryField, InputMethodManager.SHOW_IMPLICIT);
        }, 500);
    }

    // ---------------------------------------------------------------- small builders

    private LinearLayout card(LinearLayout root) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(cCard, 16));
        card.setPadding(px(16), px(14), px(16), px(16));
        root.addView(card, margins(0, 0, 0, 12));
        return card;
    }

    private TextView heading(String s) {
        TextView t = text(s, 18, cAccent, true);
        t.setPadding(0, 0, 0, px(8));
        return t;
    }

    private TextView text(String s, int sizeSp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        t.setTextColor(color);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        t.setLineSpacing(0, 1.15f);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    /** Text where the ancient letters are drawn with the bundled fonts. */
    private CharSequence withFonts(String s) {
        android.text.SpannableString span = new android.text.SpannableString(s);
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            int n = Character.charCount(cp);
            Typeface tf = null;
            if (cp >= 0x10900 && cp <= 0x1091F) tf = Fonts.get(this, Fonts.PALEO);
            else if (cp >= 0x10380 && cp <= 0x1039F) tf = Fonts.get(this, Fonts.UGARITIC);
            if (tf != null && Build.VERSION.SDK_INT >= 28) {
                span.setSpan(new android.text.style.TypefaceSpan(tf), i, i + n, 0);
            }
            i += n;
        }
        return span;
    }

    private Button button(String label, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(cAccentText);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setBackground(rounded(cAccent, 22));
        b.setPadding(px(18), 0, px(18), 0);
        b.setMinHeight(px(44));
        b.setMinimumHeight(px(44));
        b.setStateListAnimator(null);
        b.setOnClickListener(click);
        return b;
    }

    private Switch toggle(String label, String key, boolean def) {
        Switch s = new Switch(this);
        s.setText(label);
        s.setTextColor(cText);
        s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        s.setChecked(sp.getBoolean(key, def));
        s.setPadding(0, px(8), 0, px(8));
        s.setOnCheckedChangeListener((b, checked) -> sp.edit().putBoolean(key, checked).apply());
        return s;
    }

    private RadioGroup choice(String key, String def, String[] labels, String[] keys) {
        RadioGroup g = new RadioGroup(this);
        g.setOrientation(RadioGroup.VERTICAL);
        String current = sp.getString(key, def);
        for (int i = 0; i < labels.length; i++) {
            RadioButton b = new RadioButton(this);
            b.setId(View.generateViewId());
            b.setText(labels[i]);
            b.setTextColor(cText);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            final String value = keys[i];
            g.addView(b);
            if (value.equals(current)) b.setChecked(true);
            b.setOnCheckedChangeListener((btn, checked) -> {
                if (checked) sp.edit().putString(key, value).apply();
            });
        }
        return g;
    }

    private LinearLayout gridRow(boolean leftToRight) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(leftToRight ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        return row;
    }

    private View cell(String glyph, int font, String line1, String line2) {
        return cell(glyph, font, line1, line2, 26);
    }

    private View cell(String glyph, int font, String line1, String line2, int glyphSp) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        c.setPadding(px(2), px(6), px(2), px(6));
        TextView g = new TextView(this);
        g.setText(glyph);
        g.setTypeface(Fonts.get(this, font));
        g.setTextSize(TypedValue.COMPLEX_UNIT_SP, glyphSp);
        g.setSingleLine(true);
        g.setTextColor(cText);
        g.setGravity(Gravity.CENTER);
        c.addView(g);
        TextView l1 = new TextView(this);
        l1.setText(line1);
        l1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        l1.setTextColor(cMuted);
        l1.setGravity(Gravity.CENTER);
        c.addView(l1);
        if (line2 != null) {
            TextView l2 = new TextView(this);
            l2.setText(line2);
            l2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            l2.setTextColor(cAccent);
            l2.setGravity(Gravity.CENTER);
            c.addView(l2);
        }
        c.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return c;
    }

    /** Keeps the last row's cells the same width as the others. */
    private void padRow(LinearLayout row, int count, int cols) {
        if (row == null) return;
        int missing = (cols - count % cols) % cols;
        for (int i = 0; i < missing; i++) {
            View v = new View(this);
            row.addView(v, new LinearLayout.LayoutParams(0, 1, 1f));
        }
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(px(radiusDp));
        return d;
    }

    private LinearLayout.LayoutParams margins(int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(px(l), px(t), px(r), px(b));
        return p;
    }

    private int px(float v) {
        return Math.round(v * dp);
    }

    private void openSafely(Intent i) {
        try {
            startActivity(i);
        } catch (RuntimeException e) {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        }
    }

    private String versionName() {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            return info.versionName;
        } catch (Exception e) {
            return "";
        }
    }

    @SuppressWarnings("deprecation")
    private void styleSystemBars() {
        getWindow().setStatusBarColor(cBg);
        getWindow().setNavigationBarColor(cBg);
        int flags = 0;
        if (!night) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        }
        getWindow().getDecorView().setSystemUiVisibility(flags);
    }
}
