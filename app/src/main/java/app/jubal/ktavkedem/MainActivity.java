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

/**
 * Settings, laid out like Gboard's: a main list (Languages, Preferences, Theme, …) whose items open
 * their own pages, with a back arrow. Until the keyboard is turned on and picked, the main page
 * starts with the two setup steps. There is always a field to try the keyboard.
 */
public final class MainActivity extends Activity {

    private SharedPreferences sp;
    private float dp;
    private boolean night;
    private int cBg, cCard, cText, cMuted, cAccent, cAccentText, cField;

    private ScrollView scroll;
    private LinearLayout root;
    private String page = "home";
    private boolean lastReady;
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
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setPadding(px(12), px(8), px(12), px(28));
        scroll.addView(root, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);

        lastReady = isReady();
        String first = getIntent().getStringExtra("page");
        showPage(first != null ? first : "home");
        handleDemo(getIntent());
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String p = intent.getStringExtra("page");
        if (p != null) showPage(p);
        else if (intent.getBooleanExtra("demo", false)) showPage("home");
        handleDemo(intent);
    }

    @Override protected void onResume() {
        super.onResume();
        // Once the keyboard is on and picked, the setup steps leave the main page.
        boolean ready = isReady();
        if ("languages".equals(page) || ("home".equals(page) && (ready != lastReady || !ready))) showPage(page);
        lastReady = ready;
        refreshStatus();
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if ("home".equals(page)) super.onBackPressed();
        else showPage(parentOf(page));
    }

    // ---------------------------------------------------------------- pages

    private void showPage(String p) {
        page = p;
        root.removeAllViews();
        tryField = null;
        tryCard = null;
        enabledStatus = null;
        selectedStatus = null;
        if ("home".equals(p)) {
            appBar(getString(R.string.app_name), false);
            if (!isReady()) buildSetup(root);
            buildTry(root);
            buildHomeList(root);
        } else if ("languages".equals(p)) {
            appBar("שפות", true);
            buildLanguages(root);
        } else if (p.startsWith("lang:")) {
            String id = p.substring(5);
            appBar(Langs.name(this, id), true);
            buildLanguage(root, id);
        } else if ("prefs".equals(p)) {
            appBar("העדפות", true);
            buildPreferences(root);
        } else if ("theme".equals(p)) {
            appBar("ערכת נושא", true);
            buildTheme(root);
        } else if ("letters".equals(p)) {
            appBar("לוח האותיות", true);
            buildTables(root);
        } else if ("numbers".equals(p)) {
            appBar("מספרים", true);
            buildNumbers(root);
        } else if ("help".equals(p)) {
            appBar("עזרה", true);
            buildHowTo(root);
            buildDisplayCheck(root);
        } else if ("about".equals(p)) {
            appBar("אודות", true);
            buildAbout(root);
        } else {
            showPage("home");
            return;
        }
        scroll.scrollTo(0, 0);
        refreshStatus();
    }

    private static String parentOf(String p) {
        return p.startsWith("lang:") ? "languages" : "home";
    }

    /** The bar at the top: a back arrow on the sub-pages, and the page's title. */
    private void appBar(String title, boolean back) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setMinimumHeight(px(64));
        if (back) {
            Icon arrow = new Icon(this, Icon.BACK, cText);
            arrow.setContentDescription("חזרה");
            arrow.setBackground(ripple(true));
            arrow.setOnClickListener(v -> showPage(parentOf(page)));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(48), px(48));
            bar.addView(arrow, lp);
        } else {
            TextView mark = new TextView(this);
            mark.setText(Scripts.cp(0x10900));
            mark.setTypeface(Fonts.get(this, Fonts.PALEO));
            mark.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
            mark.setTextColor(0xFF1F5F82);
            mark.setGravity(Gravity.CENTER);
            mark.setBackground(rounded(0xFFFFFFFF, 10));
            mark.setElevation(px(2));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(40), px(40));
            lp.setMargins(px(4), 0, px(4), 0);
            bar.addView(mark, lp);
        }
        TextView t = text(title, 22, cText, false);
        t.setPadding(px(12), 0, px(12), 0);
        bar.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(bar, margins(0, 0, 0, 8));
    }

    private void buildTry(LinearLayout root) {
        LinearLayout card = card(root);
        card.addView(text("לנסות את המקלדת", 15, cText, true));
        tryField = new EditText(this);
        tryField.setHint("לוחצים כאן ומקלידים…");
        tryField.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        tryField.setTextColor(cText);
        tryField.setHintTextColor(cMuted);
        tryField.setMinLines(2);
        tryField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        tryField.setBackground(rounded(cField, 12));
        tryField.setPadding(px(12), px(10), px(12), px(10));
        card.addView(tryField, margins(0, 8, 0, 0));
        tryCard = card;
    }

    /** Gboard's main settings list. */
    private void buildHomeList(LinearLayout root) {
        LinearLayout g = group(root);
        List<String> on = Langs.enabled(this);
        StringBuilder names = new StringBuilder();
        for (String id : on) {
            if (names.length() > 0) names.append(", ");
            names.append(Langs.name(this, id));
        }
        g.addView(navRow(Icon.LANGUAGES, "שפות", names.length() > 0 ? names.toString() : "עוד לא נבחרו", () -> showPage("languages")));
        g.addView(navRow(Icon.PREFERENCES, "העדפות", "צליל, רטט, הגדלת האות, גובה המקלדת", () -> showPage("prefs")));
        g.addView(navRow(Icon.THEME, "ערכת נושא", "בהיר וכהה לפי הטלפון, צבעים כמו ב-Gboard", () -> showPage("theme")));
        LinearLayout g2 = group(root);
        g2.addView(navRow(Icon.LETTERS, "לוח האותיות", "כל האותיות, עם התעתיק והאות העברית", () -> showPage("letters")));
        g2.addView(navRow(Icon.NUMBERS, "מספרים", "ספרות כנעניות, מספרי יתדות ומילות מספר", () -> showPage("numbers")));
        LinearLayout g3 = group(root);
        g3.addView(navRow(Icon.HELP, "עזרה", "איך משתמשים, ובדיקת תצוגה בטלפון", () -> showPage("help")));
        g3.addView(navRow(Icon.ABOUT, "אודות", "גרסה " + versionName(), () -> showPage("about")));
    }

    /**
     * Like other keyboards: each language is its own entry in the phone's list of input methods,
     * turned on or off in Android's own language screen for this keyboard.
     */
    private void buildLanguages(LinearLayout root) {
        List<String> on = Langs.enabled(this);
        LinearLayout g = group(root);
        if (on.isEmpty()) g.addView(infoRow("עוד לא נבחרו שפות. מפעילים את המקלדת במסך הראשי, ואז בוחרים כאן שפות."));
        for (String id : on) g.addView(languageRow(id, null, () -> showPage("lang:" + id)));
        Button manage = button("הוספה או הסרה של שפות", v -> openLanguageEnabler());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(px(8), px(4), px(8), px(12));
        root.addView(manage, lp);
        TextView note = text("כל שפה מופיעה בנפרד ברשימת שיטות ההזנה של הטלפון, כמו בשאר המקלדות: " + P() + ", " + U()
                + ". הגלובוס עובר ביניהן ואל המקלדות האחרות, ולחיצה ארוכה עליו פותחת את הרשימה. "
                + "בחלון של אנדרואיד מסמנים את השפות הרצויות (אם מופיע למעלה \"שפות המערכת\", מכבים אותו קודם).", 13, cMuted, false);
        note.setPadding(px(12), px(4), px(12), 0);
        root.addView(note);
    }

    /** Android's own screen for choosing this keyboard's languages, as for any keyboard. */
    private void openLanguageEnabler() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.showInputMethodAndSubtypeEnabler(Langs.imeId(this));
        } catch (RuntimeException e) {
            Intent i = new Intent(Settings.ACTION_INPUT_METHOD_SUBTYPE_SETTINGS);
            i.putExtra(Settings.EXTRA_INPUT_METHOD_ID, Langs.imeId(this));
            openSafely(i);
        }
    }

    /** One language's own settings, as when tapping a language in Gboard. */
    private void buildLanguage(LinearLayout root, String id) {
        sectionHeader(root, "פריסה");
        LinearLayout g = group(root);
        String layout = Scripts.UGARITIC.equals(id)
                ? "סדר האלף-בית האוגריתי: 11, 11 ו-8 אותיות בשורות"
                : "כמו המקלדת העברית, בלי האותיות הסופיות";
        g.addView(infoRow(layout));
        sectionHeader(root, "מקשים");
        LinearLayout k = group(root);
        if (Scripts.UGARITIC.equals(id)) {
            TextView t = text("מה להציג בפינת המקש", 16, cText, false);
            t.setPadding(px(16), px(14), px(16), px(2));
            k.addView(t);
            RadioGroup rg = choice(Prefs.UGARITIC_HINTS, Prefs.HINTS_LATIN,
                    new String[]{"תעתיק לטיני (ʾa, b, g, ḫ…)", "הצליל באותיות עבריות (אַ, ב, ג, ח׳…)", "כלום"},
                    new String[]{Prefs.HINTS_LATIN, Prefs.HINTS_HEBREW, Prefs.HINTS_NONE});
            rg.setPadding(px(12), 0, px(12), px(10));
            k.addView(rg);
        } else {
            k.addView(switchRow("האות העברית בפינת המקש", "א, ב, ג… ליד כל אות פיניקית", Prefs.PALEO_HINTS, true));
        }
    }

    /** Like Gboard's Preferences: key press, and layout. */
    private void buildPreferences(LinearLayout root) {
        sectionHeader(root, "לחיצה על מקש");
        LinearLayout g = group(root);
        g.addView(switchRow("צליל בלחיצה", null, Prefs.SOUND, false));
        g.addView(switchRow("רטט בלחיצה", null, Prefs.VIBRATE, true));
        g.addView(switchRow("הגדלת האות בזמן הלחיצה", "חלונית מעל המקש", Prefs.PREVIEW, true));
        sectionHeader(root, "פריסה");
        LinearLayout h = group(root);
        TextView t = text("גובה המקלדת", 16, cText, false);
        t.setPadding(px(16), px(14), px(16), px(2));
        h.addView(t);
        RadioGroup rg = choice(Prefs.HEIGHT, "normal",
                new String[]{"אוטומטי – באותן מידות כמו Gboard בטלפון הזה (מומלץ)", "נמוך יותר", "גבוה יותר"},
                new String[]{"normal", "small", "large"});
        rg.setPadding(px(12), 0, px(12), px(10));
        h.addView(rg);
    }

    private void buildTheme(LinearLayout root) {
        LinearLayout g = group(root);
        g.addView(infoRow("בהיר או כהה – לפי הגדרת הטלפון, כמו ב-Gboard."));
        if (Build.VERSION.SDK_INT >= 31) {
            g.addView(switchRow("צבעים לפי הטפט", "כמו Gboard באנדרואיד 12 ומעלה", Prefs.DYNAMIC, true));
        } else {
            g.addView(infoRow("הצבעים הם הצבעים הרגילים של Gboard (צבעים לפי הטפט יש רק מאנדרואיד 12)."));
        }
    }

    // ---------------------------------------------------------------- Gboard-style rows

    /** A rounded group of rows. */
    private LinearLayout group(LinearLayout root) {
        LinearLayout g = new LinearLayout(this);
        g.setOrientation(LinearLayout.VERTICAL);
        g.setBackground(rounded(cCard, 20));
        g.setPadding(0, px(6), 0, px(6));
        g.setClipToOutline(true);
        root.addView(g, margins(0, 0, 0, 12));
        return g;
    }

    private void sectionHeader(LinearLayout root, String title) {
        TextView t = text(title, 14, cAccent, true);
        t.setPadding(px(16), px(10), px(16), px(8));
        root.addView(t);
    }

    private View navRow(int icon, String title, String summary, Runnable click) {
        LinearLayout row = rowBase(click);
        Icon i = new Icon(this, icon, cMuted);
        row.addView(i, new LinearLayout.LayoutParams(px(24), px(24)));
        row.addView(titles(title, summary), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private View languageRow(String id, Runnable remove, Runnable click) {
        LinearLayout row = rowBase(click);
        TextView g = new TextView(this);
        g.setText(Langs.sample(id));
        g.setTypeface(Fonts.get(this, Langs.font(id)));
        g.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        g.setTextColor(cText);
        g.setGravity(Gravity.CENTER);
        row.addView(g, new LinearLayout.LayoutParams(px(28), ViewGroup.LayoutParams.WRAP_CONTENT));
        String summary = Scripts.UGARITIC.equals(id) ? "סדר האלף-בית האוגריתי" : "כמו המקלדת העברית";
        row.addView(titles(Langs.name(this, id), summary), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (remove != null) {
            Icon x = new Icon(this, Icon.REMOVE, cMuted);
            x.setContentDescription("הסרה");
            x.setBackground(ripple(true));
            x.setOnClickListener(v -> remove.run());
            row.addView(x, new LinearLayout.LayoutParams(px(40), px(40)));
        }
        return row;
    }

    private View switchRow(String title, String summary, String key, boolean def) {
        Switch sw = new Switch(this);
        LinearLayout row = rowBase(() -> sw.setChecked(!sw.isChecked()));
        row.addView(titles(title, summary), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        sw.setChecked(sp.getBoolean(key, def));
        sw.setOnCheckedChangeListener((b, checked) -> sp.edit().putBoolean(key, checked).apply());
        row.addView(sw);
        return row;
    }

    private View infoRow(String s) {
        TextView t = text(s, 14, cMuted, false);
        t.setPadding(px(16), px(12), px(16), px(12));
        return t;
    }

    private LinearLayout rowBase(Runnable click) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(px(64));
        row.setPadding(px(16), px(10), px(12), px(10));
        if (click != null) {
            row.setBackground(ripple(false));
            row.setOnClickListener(v -> click.run());
        }
        return row;
    }

    private LinearLayout titles(String title, String summary) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(px(16), 0, px(8), 0);
        box.addView(text(title, 17, cText, false));
        if (summary != null && !summary.isEmpty()) box.addView(text(summary, 14, cMuted, false));
        return box;
    }

    private android.graphics.drawable.Drawable ripple(boolean round) {
        TypedValue tv = new TypedValue();
        getTheme().resolveAttribute(round ? android.R.attr.selectableItemBackgroundBorderless
                : android.R.attr.selectableItemBackground, tv, true);
        return getDrawable(tv.resourceId);
    }

    private boolean isReady() {
        return isEnabled() && isSelected();
    }

    private boolean isEnabled() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm == null) return false;
        for (InputMethodInfo info : imm.getEnabledInputMethodList()) {
            if (getPackageName().equals(info.getPackageName())) return true;
        }
        return false;
    }

    private boolean isSelected() {
        String current = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        return current != null && current.startsWith(getPackageName() + "/");
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) refreshStatus();
    }

    // ---------------------------------------------------------------- sections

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

        card.addView(text("2. לבחור שפות", 16, cText, true));
        card.addView(text("כדי ש" + P() + " ו" + U() + " יופיעו כל אחת בנפרד ברשימת המקלדות, כמו בשאר המקלדות: "
                + "בחלון שייפתח מסמנים את שתיהן (אם מופיע למעלה \"שפות המערכת\", מכבים אותו קודם).", 14, cMuted, false));
        card.addView(button("בחירת שפות", v -> openLanguageEnabler()), margins(0, 6, 0, 0));
        List<String> onNow = Langs.enabled(this);
        card.addView(text(onNow.size() == Langs.ALL.length ? "✅ שתי השפות נבחרו" : "⬜ נבחרו: " + onNow.size() + " מתוך " + Langs.ALL.length, 14, cText, false), margins(0, 6, 0, 14));

        card.addView(text("3. לבחור בה", 16, cText, true));
        card.addView(text("בחלון שייפתח, בוחרים \"Qedem\". חוזרים למקלדת הרגילה בכל רגע עם מקש הגלובוס שבמקלדת.", 14, cMuted, false));
        card.addView(button("בחירת מקלדת", v -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showInputMethodPicker();
        }), margins(0, 6, 0, 0));
        selectedStatus = text("", 14, cText, false);
        card.addView(selectedStatus, margins(0, 6, 0, 0));
    }

    private void buildHowTo(LinearLayout root) {
        LinearLayout card = card(root);
        card.addView(heading("איך משתמשים"));
        String sep1 = Scripts.cp(Scripts.PALEO_WORD_SEPARATOR);
        String sep2 = Scripts.cp(Scripts.UGARITIC_WORD_DIVIDER);
        String[] lines = {
            "כל שפה היא שיטת הזנה נפרדת ברשימה של הטלפון, כמו בשאר המקלדות: " + P() + " ו" + U() + ". בפס העליון של המקלדת עוברים ביניהן בנגיעה.",
            P() + " מסודרת כמו המקלדת העברית, בלי האותיות הסופיות (ך ם ן ף ץ), כי בכתב הפיניקי אין סופיות.",
            U() + " מסודרת לפי סדר האלף-בית האוגריתי (ʾa b g ḫ d…): 11 אותיות בשורה הראשונה והשנייה ו-8 בשלישית.",
            "המקש " + sep1 + " / " + sep2 + " הוא מפריד מילים, כמו בכתובות העתיקות.",
            LTR("?123") + " – מספרים כמו שכתבו אותם: בפיניקית הספרות הכנעניות (קווים ל-1 עד 9, וסימנים ל-10, 20, 100). "
                    + "באוגריתית מספרי היתדות שבתעודות המנהל, ובמקש " + Scripts.UGARITIC_NUMBER_WORDS[0]
                    + " מילות המספר, כי כך כתבו בדרך כלל מספרים (ʾaḥd = 1, ṯn = 2…).",
            LTR("=\\<") + " – הספרות הרגילות וסימנים נוספים.",
            "הגלובוס – השפה או המקלדת הבאה ברשימה של הטלפון. לחיצה ארוכה על הגלובוס או על הרווח – רשימת שיטות ההזנה.",
            "ארבעת הריבועים בפס העליון פותחים את המסך הזה, והחץ למטה מסתיר את המקלדת. המראה, והמעבר בין בהיר לכהה, כמו ב-Gboard.",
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

    private void buildAbout(LinearLayout root) {
        LinearLayout card = card(root);
        card.addView(text("Qedem – מקלדת לכתבים עתיקים: " + P() + ", " + U() + ".", 14, cText, false), margins(0, 0, 0, 6));
        card.addView(text("המקלדת לא שומרת את מה שמקלידים ואין לה הרשאת אינטרנט.", 13, cMuted, false));
        card.addView(text("גופנים: Noto Sans Phoenician, Noto Sans Ugaritic ו-Noto Sans Cuneiform, ברישיון SIL Open Font License 1.1.", 13, cMuted, false), margins(0, 4, 0, 0));
        card.addView(text("גרסה " + versionName(), 13, cMuted, false), margins(0, 4, 0, 0));
    }

    // ---------------------------------------------------------------- status

    private void refreshStatus() {
        if (enabledStatus == null) return;
        boolean enabled = isEnabled();
        boolean selected = isSelected();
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
        if (script != null) e.putString(Prefs.DEMO_SCRIPT, script);
        if (intent.hasExtra("dynamic")) e.putBoolean(Prefs.DYNAMIC, intent.getBooleanExtra("dynamic", true));
        e.apply();
        for (String tag : new String[]{"en", "he", "ru", "ar", "de", "fr", "es"}) {
            java.util.Locale l = java.util.Locale.forLanguageTag(tag);
            android.util.Log.i("KedemNames", tag + ": " + Langs.base(l, Scripts.PALEO) + " | " + Langs.base(l, Scripts.UGARITIC));
        }
        android.util.Log.i("KedemNames", "phone: " + Langs.name(this, Scripts.PALEO) + " | " + Langs.name(this, Scripts.UGARITIC));
        scroll.postDelayed(() -> {
            if (tryField == null) return;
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
