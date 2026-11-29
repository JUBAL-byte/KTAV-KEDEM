package app.jubal.ktavkedem;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws the keyboard and turns touches into key presses.
 * Top: a toolbar (settings on the left, the current language in the middle, "hide" on the right).
 * Below: four rows of keys. Long-press on the globe, or a tap on the language, opens the language list.
 */
final class KeyboardView extends View {

    interface Listener {
        void onKey(Key key);
        void onBackspace();
        void onPress(Key key);
        void onScript(String script);
        void onHide();
        /** Opens the settings; page "languages" for the language settings, null for the main page. */
        void onSettings(String page);
        void onPicker();
    }

    static final int ENTER_RETURN = 0;
    static final int ENTER_SEND = 1;
    static final int ENTER_SEARCH = 2;
    static final int ENTER_GO = 3;
    static final int ENTER_DONE = 4;

    private static final String TAG = "KedemGeom";

    private static final int ZONE_NONE = -1;
    private static final int ZONE_SETTINGS = 0;
    private static final int ZONE_LANG = 1;
    private static final int ZONE_HIDE = 2;
    private static final String[] ZONE_IDS = {"settings", "lang", "hide"};

    private static final String MENU_KEYBOARDS = "#keyboards";
    private static final String MENU_SETTINGS = "#settings";

    private static final int REPEAT_START_MS = 400;
    private static final int REPEAT_MS = 55;
    private static final int LONG_PRESS_MS = 450;

    private final Listener listener;
    private final float dp;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF r1 = new RectF();
    private final RectF r2 = new RectF();
    private final Paint.FontMetrics fm = new Paint.FontMetrics();

    private List<List<Key>> rows = new ArrayList<>();
    private Prefs.Values values;
    private String script = Scripts.PALEO;
    private int page = Layouts.LETTERS;
    private int enterIcon = ENTER_RETURN;

    private float rowH;
    private float stripH;
    private float bottomPad;
    private final RectF[] zones = {new RectF(), new RectF(), new RectF()};

    /** The language list (long-press on the globe): languages, then "change keyboard" and settings. */
    private boolean menuOpen;
    private final List<String> menuIds = new ArrayList<>();
    private final List<RectF> menuRects = new ArrayList<>();
    private int menuPressed = -1;
    /** The menu was opened by a long-press that is still going: its lift must not close the menu. */
    private boolean menuHeldOpen;

    private int cBg, cKey, cKeyFn, cKeyStrong, cKeyStrongText, cKeyPressed, cKeyFnPressed, cKeyStrongPressed,
            cText, cHint, cIcon, cAccent, cAccentPressed, cAccentText, cPreview, cShadow, cPill, cPillText;
    private boolean night;

    private int activePointer = -1;
    private Key activeKey;
    private boolean longFired;
    private int stripPointer = -1;
    private int stripZone = ZONE_NONE;

    private final Runnable repeat = new Runnable() {
        @Override public void run() {
            if (activeKey != null && activeKey.type == Key.BACKSPACE) {
                listener.onBackspace();
                handler.postDelayed(this, REPEAT_MS);
            }
        }
    };

    private final Runnable longPress = new Runnable() {
        @Override public void run() {
            if (activeKey == null) return;
            if (activeKey.type == Key.SPACE) {
                longFired = true;
                listener.onPicker();
                invalidate();
            } else if (activeKey.type == Key.GLOBE) {
                longFired = true;
                openMenu();
                menuHeldOpen = true;
            }
        }
    };

    KeyboardView(Context context, Listener listener) {
        super(context);
        this.listener = listener;
        this.dp = context.getResources().getDisplayMetrics().density;
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        loadColors();
    }

    void configure(Prefs.Values v, String script, int page) {
        cancelTouch();
        menuOpen = false;
        this.values = v;
        loadColors();
        this.script = script;
        this.page = page;
        this.rows = Layouts.build(script, page, v);
        computeSizes();
        if (getWidth() > 0) layoutKeys(getWidth());
        requestLayout();
        invalidate();
    }

    void setEnterIcon(int icon) {
        enterIcon = icon;
        invalidate();
    }

    String script() {
        return script;
    }

    int page() {
        return page;
    }

    int backgroundColor() {
        return cBg;
    }

    boolean isNight() {
        return night;
    }

    // ---------------------------------------------------------------- colours and sizes

    /**
     * Gboard's colours (measured from Gboard itself): on Android 12+ taken from the wallpaper
     * (Material You), otherwise Gboard's default blue-grey. Light or dark follows the phone.
     */
    private void loadColors() {
        night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        boolean dynamic = Build.VERSION.SDK_INT >= 31 && (values == null || values.dynamic);
        if (!(dynamic && loadDynamicColors())) {
            if (night) {
                cBg = 0xFF191C1E; cKey = 0xFF2E3133; cKeyFn = 0xFF454749; cKeyStrong = 0xFF9AAEBB;
                cText = 0xFFF0F0F3; cAccent = 0xFFC1E8FF; cAccentText = 0xFF191C1E; cKeyStrongText = 0xFF191C1E;
            } else {
                cBg = 0xFFF0F0F3; cKey = 0xFFFFFFFF; cKeyFn = 0xFFD1E5F4; cKeyStrong = 0xFFB5CAD7;
                cText = 0xFF191C1E; cAccent = 0xFF76D1FF; cAccentText = 0xFF191C1E; cKeyStrongText = 0xFF191C1E;
            }
        }
        cIcon = cText;
        cHint = blend(cText, cKey, 0.72f);
        cKeyPressed = blend(cText, cKey, 0.14f);
        cKeyFnPressed = blend(cText, cKeyFn, 0.14f);
        cKeyStrongPressed = blend(cText, cKeyStrong, 0.16f);
        cAccentPressed = blend(cAccentText, cAccent, 0.16f);
        cPreview = night ? cKeyFn : cKey;
        cShadow = night ? 0x80000000 : 0x40000000;
        cPill = cKeyFn;
        cPillText = cText;
    }

    private boolean loadDynamicColors() {
        try {
            Context c = getContext();
            if (night) {
                cBg = c.getColor(android.R.color.system_neutral1_900);
                cKey = c.getColor(android.R.color.system_neutral1_800);
                cKeyFn = c.getColor(android.R.color.system_neutral1_700);
                cKeyStrong = c.getColor(android.R.color.system_accent2_300);
                cKeyStrongText = c.getColor(android.R.color.system_neutral1_900);
                cText = c.getColor(android.R.color.system_neutral1_50);
                cAccent = c.getColor(android.R.color.system_accent1_100);
                cAccentText = c.getColor(android.R.color.system_neutral1_900);
            } else {
                cBg = c.getColor(android.R.color.system_neutral1_50);
                cKey = c.getColor(android.R.color.system_neutral1_0);
                cKeyFn = c.getColor(android.R.color.system_accent2_100);
                cKeyStrong = c.getColor(android.R.color.system_accent2_200);
                cKeyStrongText = c.getColor(android.R.color.system_neutral1_900);
                cText = c.getColor(android.R.color.system_neutral1_900);
                cAccent = c.getColor(android.R.color.system_accent1_200);
                cAccentText = c.getColor(android.R.color.system_neutral1_900);
            }
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** Mixes a little of {@code top} into {@code base}. */
    private static int blend(int top, int base, float amount) {
        int r = Math.round(((base >> 16) & 0xFF) * (1 - amount) + ((top >> 16) & 0xFF) * amount);
        int g = Math.round(((base >> 8) & 0xFF) * (1 - amount) + ((top >> 8) & 0xFF) * amount);
        int b = Math.round((base & 0xFF) * (1 - amount) + (top & 0xFF) * amount);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    /**
     * Key sizes as Gboard uses them, measured on Gboard itself on several screens. Gboard keeps the
     * same size in dp whatever the screen's height, and steps it by the screen's smallest width:
     * below 360dp (small phones like the Qin) rows are 47.7dp apart, up to 400dp 50.3dp, above that
     * 58.7dp; the toolbar takes 47dp / 52.5dp above the first row. Landscape gets smaller rows.
     */
    private void computeSizes() {
        DisplayMetrics dm = getResources().getDisplayMetrics();
        float widthDp = dm.widthPixels / dm.density;
        float heightDp = Math.max(dm.heightPixels, 1) / dm.density;
        int sw = getResources().getConfiguration().smallestScreenWidthDp;
        if (sw <= 0 || sw == Configuration.SMALLEST_SCREEN_WIDTH_DP_UNDEFINED) sw = (int) Math.min(widthDp, heightDp);

        float pitch;
        float above;
        if (sw < 360) {
            pitch = 47.7f;
            above = 47f;
        } else if (sw < 400) {
            pitch = 50.3f;
            above = 52.5f;
        } else {
            pitch = 58.7f;
            above = 52.5f;
        }
        if (widthDp > heightDp) {
            // Landscape: keep the keyboard to about half the screen's height.
            above = Math.min(above, 44f);
            float fit = (heightDp * 0.55f - above) / 4f;
            pitch = Math.max(30f, Math.min(pitch, fit));
        }
        String h = values == null ? "normal" : values.height;
        float mul = 1f;
        if ("small".equals(h)) mul = 0.88f;
        else if ("large".equals(h)) mul = 1.12f;

        rowH = pitch * mul * dp;
        // Keys are drawn inset by 12% of the row at top and bottom (see drawKey), as in Gboard.
        stripH = Math.round((above - 0.12f * pitch) * mul * dp);
        // Gboard's margin under the last row, measured the same way.
        bottomPad = (sw < 360 ? 2.7f : sw < 400 ? 5f : 7.6f) * dp;
    }

    @Override protected void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        loadColors();
        computeSizes();
        requestLayout();
        invalidate();
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        if (rowH == 0) computeSizes();
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = (int) Math.ceil(stripH + rows.size() * rowH + bottomPad);
        setMeasuredDimension(w, h);
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        layoutKeys(right - left);
        if (values != null && values.demo) post(this::logGeometry);
    }

    private void layoutKeys(int w) {
        float maxUnits = 0f;
        for (List<Key> row : rows) maxUnits = Math.max(maxUnits, units(row));
        if (maxUnits <= 0) maxUnits = 10f;
        float unitW = w / maxUnits;
        for (int r = 0; r < rows.size(); r++) {
            List<Key> row = rows.get(r);
            float x = (w - units(row) * unitW) / 2f;
            float y = stripH + r * rowH;
            for (Key k : row) {
                k.rect.set(x, y, x + k.units * unitW, y + rowH);
                x += k.units * unitW;
            }
        }
        zones[ZONE_SETTINGS].set(0, 0, w * 0.13f, stripH);
        zones[ZONE_LANG].set(w * 0.13f, 0, w * 0.87f, stripH);
        zones[ZONE_HIDE].set(w * 0.87f, 0, w, stripH);
        if (menuOpen) layoutMenu(w);
    }

    private static float units(List<Key> row) {
        float u = 0;
        for (Key k : row) u += k.units;
        return u;
    }

    /** Only for the automatic check on the emulator: where each key is on the screen. */
    private void logGeometry() {
        int[] loc = new int[2];
        getLocationOnScreen(loc);
        Log.i(TAG, "layout script=" + script + " page=" + page);
        for (List<Key> row : rows) {
            for (Key k : row) {
                Log.i(TAG, "key id=" + k.id() + " x=" + (int) (loc[0] + k.rect.centerX())
                        + " y=" + (int) (loc[1] + k.rect.centerY()) + " ");
            }
        }
        for (int i = 0; i < zones.length; i++) {
            Log.i(TAG, "key id=" + ZONE_IDS[i] + " x=" + (int) (loc[0] + zones[i].centerX())
                    + " y=" + (int) (loc[1] + zones[i].centerY()) + " ");
        }
        if (menuOpen) {
            for (int i = 0; i < menuIds.size(); i++) {
                Log.i(TAG, "key id=menu-" + menuIds.get(i).replace("#", "") + " x=" + (int) (loc[0] + menuRects.get(i).centerX())
                        + " y=" + (int) (loc[1] + menuRects.get(i).centerY()) + " ");
            }
        }
    }

    // ---------------------------------------------------------------- drawing

    @Override protected void onDraw(Canvas canvas) {
        canvas.drawColor(cBg);
        drawStrip(canvas);
        for (List<Key> row : rows) {
            for (Key k : row) drawKey(canvas, k, k == activeKey && !longFired);
        }
        if (activeKey != null && activeKey.type == Key.CHAR && !longFired && values != null && values.preview) {
            drawPreview(canvas, activeKey);
        }
        if (menuOpen) drawMenu(canvas);
    }

    private void drawStrip(Canvas canvas) {
        drawLanguageChip(canvas, zones[ZONE_LANG]);

        float s = stripH * 0.62f;
        // Left: four rounded squares (like Gboard's menu button) — opens the settings.
        RectF z = zones[ZONE_SETTINGS];
        float cx = z.centerX(), cy = z.centerY();
        float sq = s * 0.27f, gap = s * 0.1f, rr = sq * 0.3f;
        fill.setColor(cIcon);
        for (int i = 0; i < 4; i++) {
            float x0 = cx - gap / 2f - sq + (i % 2) * (sq + gap);
            float y0 = cy - gap / 2f - sq + (i / 2) * (sq + gap);
            r2.set(x0, y0, x0 + sq, y0 + sq);
            canvas.drawRoundRect(r2, rr, rr, fill);
        }
        // Right: a chevron that hides the keyboard.
        line.setColor(cIcon);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Math.max(1.5f * dp, stripH * 0.06f));
        z = zones[ZONE_HIDE];
        cx = z.centerX();
        cy = z.centerY();
        path.reset();
        path.moveTo(cx - s * 0.36f, cy - s * 0.14f);
        path.lineTo(cx, cy + s * 0.2f);
        path.lineTo(cx + s * 0.36f, cy - s * 0.14f);
        canvas.drawPath(path, line);
    }

    /** The current language, with its first letter and a small arrow: tap to choose another. */
    private void drawLanguageChip(Canvas canvas, RectF zone) {
        String label = Langs.name(getContext(), script);
        String glyph = Langs.sample(script);
        text.setTypeface(Fonts.get(getContext(), Langs.font(script)));
        text.setTextSize(stripH * 0.42f);
        text.setTextAlign(Paint.Align.LEFT);
        labelPaint.setTypeface(Typeface.DEFAULT_BOLD);
        labelPaint.setTextAlign(Paint.Align.LEFT);
        labelPaint.setTextSize(stripH * 0.31f);
        float glyphW = text.measureText(glyph);
        float labelW = labelPaint.measureText(label);
        float arrow = stripH * 0.22f;
        float gap = 6 * dp;
        float total = glyphW + gap + labelW + gap + arrow;
        float maxW = zone.width() - 16 * dp;
        if (total > maxW) {
            float k = maxW / total;
            text.setTextSize(text.getTextSize() * k);
            labelPaint.setTextSize(labelPaint.getTextSize() * k);
            glyphW = text.measureText(glyph);
            labelW = labelPaint.measureText(label);
            total = glyphW + gap + labelW + gap + arrow;
        }
        float padY = stripH * 0.16f;
        r1.set(zone.centerX() - total / 2f - 12 * dp, zone.top + padY, zone.centerX() + total / 2f + 12 * dp, zone.bottom - padY);
        fill.setColor(menuOpen || stripZone == ZONE_LANG ? cKeyFnPressed : cPill);
        canvas.drawRoundRect(r1, r1.height() / 2f, r1.height() / 2f, fill);

        float x = r1.centerX() - total / 2f;
        float cy = r1.centerY();
        // Reading order follows the name's language: the letter first, on the reading side.
        boolean rtl = Langs.isHebrew(getContext());
        float glyphX = rtl ? x + arrow + gap + labelW + gap : x;
        float labelX = rtl ? x + arrow + gap : x + glyphW + gap;
        float arrowX = rtl ? x : x + glyphW + gap + labelW + gap;
        text.setColor(cPillText);
        canvas.drawText(glyph, glyphX, baseline(text, cy), text);
        labelPaint.setColor(cPillText);
        canvas.drawText(label, labelX, baseline(labelPaint, cy), labelPaint);
        line.setColor(cPillText);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Math.max(1.3f * dp, stripH * 0.045f));
        path.reset();
        path.moveTo(arrowX, cy - arrow * 0.25f);
        path.lineTo(arrowX + arrow / 2f, cy + arrow * 0.25f);
        path.lineTo(arrowX + arrow, cy - arrow * 0.25f);
        canvas.drawPath(path, line);
    }

    // ---------------------------------------------------------------- language list

    private void openMenu() {
        handler.removeCallbacks(repeat);
        handler.removeCallbacks(longPress);
        activeKey = null;
        activePointer = -1;
        menuOpen = true;
        menuPressed = -1;
        menuIds.clear();
        menuIds.addAll(values != null ? values.langs : java.util.Arrays.asList(Langs.ALL));
        menuIds.add(MENU_KEYBOARDS);
        menuIds.add(MENU_SETTINGS);
        if (getWidth() > 0) layoutMenu(getWidth());
        if (values != null && values.demo) post(this::logGeometry);
        invalidate();
    }

    private void closeMenu() {
        menuOpen = false;
        menuPressed = -1;
        invalidate();
    }

    /** Gboard-style popup: a card over the keys, by the globe key, one row per item. */
    private final RectF menuCard = new RectF();

    private void layoutMenu(int w) {
        menuRects.clear();
        int n = menuIds.size();
        float bottom = stripH + rows.size() * rowH - 6 * dp;
        float topLimit = stripH + 6 * dp;
        float pad = 8 * dp;
        float gap = 9 * dp;  // space for the divider before "change keyboard"
        float itemH = Math.min(46 * dp, (bottom - topLimit - 2 * pad - gap) / Math.max(1, n));
        float cardW = Math.min(w * 0.8f, 300 * dp);
        boolean rtl = Langs.isHebrew(getContext());
        float left = rtl ? w - cardW - 8 * dp : 8 * dp;
        float top = bottom - (n * itemH + 2 * pad + gap);
        menuCard.set(left, top, left + cardW, bottom);
        float y = top + pad;
        for (int i = 0; i < n; i++) {
            if (MENU_KEYBOARDS.equals(menuIds.get(i))) y += gap;
            menuRects.add(new RectF(left, y, left + cardW, y + itemH));
            y += itemH;
        }
    }

    private String menuLabel(String id) {
        boolean he = Langs.isHebrew(getContext());
        if (MENU_KEYBOARDS.equals(id)) return he ? "החלפת מקלדת" : "Change keyboard";
        if (MENU_SETTINGS.equals(id)) return he ? "הגדרות שפות" : "Language settings";
        return Langs.name(getContext(), id);
    }

    private void drawMenu(Canvas canvas) {
        float rad = 16 * dp;
        fill.setColor(cShadow);
        r2.set(menuCard.left - 1 * dp, menuCard.top + 1 * dp, menuCard.right + 1 * dp, menuCard.bottom + 3 * dp);
        canvas.drawRoundRect(r2, rad, rad, fill);
        fill.setColor(night ? cKeyFn : cKey);
        canvas.drawRoundRect(menuCard, rad, rad, fill);
        boolean rtl = Langs.isHebrew(getContext());
        float pad = 18 * dp;
        for (int i = 0; i < menuIds.size(); i++) {
            String id = menuIds.get(i);
            RectF r = menuRects.get(i);
            if (MENU_KEYBOARDS.equals(id)) {
                fill.setColor(blend(cText, night ? cKeyFn : cKey, 0.15f));
                canvas.drawRect(r.left + pad, r.top - 5 * dp, r.right - pad, r.top - 5 * dp + Math.max(1f, dp), fill);
            }
            if (i == menuPressed) {
                fill.setColor(night ? cKeyFnPressed : cKeyPressed);
                r1.set(r.left + 6 * dp, r.top, r.right - 6 * dp, r.bottom);
                canvas.drawRoundRect(r1, 10 * dp, 10 * dp, fill);
            }
            boolean language = !id.startsWith("#");
            boolean current = id.equals(script);
            float cy = r.centerY();
            float size = Math.min(15.5f * dp * getResources().getConfiguration().fontScale, r.height() * 0.4f);
            float glyphSpace = 0;
            if (language) {
                text.setTypeface(Fonts.get(getContext(), Langs.font(id)));
                text.setTextSize(size * 1.3f);
                text.setColor(cText);
                text.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
                String g = Langs.sample(id);
                canvas.drawText(g, rtl ? r.right - pad : r.left + pad, baseline(text, cy), text);
                glyphSpace = Math.max(text.measureText(g), size * 1.2f) + 12 * dp;
            }
            labelPaint.setTypeface(Typeface.DEFAULT);
            labelPaint.setTextSize(size);
            labelPaint.setColor(cText);
            labelPaint.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT);
            canvas.drawText(menuLabel(id), rtl ? r.right - pad - glyphSpace : r.left + pad + glyphSpace,
                    baseline(labelPaint, cy), labelPaint);
            labelPaint.setTextAlign(Paint.Align.LEFT);
            if (current) {
                // A check mark on the far side, as in Gboard's list.
                float cx = rtl ? r.left + pad + size * 0.5f : r.right - pad - size * 0.5f;
                float k = size * 0.55f;
                line.setColor(cText);
                line.setStyle(Paint.Style.STROKE);
                line.setStrokeWidth(Math.max(1.6f * dp, size * 0.12f));
                path.reset();
                path.moveTo(cx - k, cy);
                path.lineTo(cx - k * 0.3f, cy + k * 0.7f);
                path.lineTo(cx + k, cy - k * 0.7f);
                canvas.drawPath(path, line);
            }
        }
    }

    private int menuItemAt(float x, float y) {
        for (int i = 0; i < menuRects.size(); i++) {
            if (menuRects.get(i).contains(x, y)) return i;
        }
        return -1;
    }

    private void performMenu(int i) {
        String id = menuIds.get(i);
        closeMenu();
        if (MENU_KEYBOARDS.equals(id)) listener.onPicker();
        else if (MENU_SETTINGS.equals(id)) listener.onSettings("languages");
        else listener.onScript(id);
    }

    private void drawKey(Canvas canvas, Key k, boolean pressed) {
        float unitW = k.rect.width() / k.units;
        float padX = Math.max(1.2f * dp, Math.min(2.4f * dp, unitW * 0.06f));
        float padY = rowH * 0.12f;
        r1.set(k.rect.left + padX, k.rect.top + padY, k.rect.right - padX, k.rect.bottom - padY);
        float rad = Math.min(6.5f * dp, r1.height() * 0.17f);

        int color;
        if (k.type == Key.ENTER) color = pressed ? cAccentPressed : cAccent;
        else if (k.tone == Key.TONE_STRONG) color = pressed ? cKeyStrongPressed : cKeyStrong;
        else if (k.tone == Key.TONE_FUNCTION) color = pressed ? cKeyFnPressed : cKeyFn;
        else color = pressed ? cKeyPressed : cKey;

        fill.setColor(color);
        canvas.drawRoundRect(r1, rad, rad, fill);

        float cx = r1.centerX();
        float cy = r1.centerY();
        float icon = Math.min(r1.height() * 0.42f, r1.width() * 0.5f);

        switch (k.type) {
            case Key.CHAR: {
                boolean ancient = k.font != Fonts.DEFAULT;
                float size = rowH * (ancient ? 0.48f : 0.42f);
                // With a corner hint, keep the letter a little lower and narrower so they don't touch.
                boolean hinted = k.hint != null;
                float y = cy + (hinted ? rowH * 0.07f : 0f);
                float x = cx - (hinted ? r1.width() * 0.04f : 0f);
                drawLabel(canvas, k.label, k.font, size, r1.width() * (hinted ? 0.7f : 0.8f), x, y, cText);
                if (k.hint != null) {
                    text.setTypeface(Typeface.DEFAULT);
                    text.setTextSize(rowH * 0.21f);
                    text.setColor(cHint);
                    text.setTextAlign(Paint.Align.RIGHT);
                    text.getFontMetrics(fm);
                    canvas.drawText(k.hint, r1.right - Math.max(2.5f * dp, r1.width() * 0.07f), r1.top - fm.ascent + 1.5f * dp, text);
                }
                break;
            }
            case Key.SPACE:
                drawLabel(canvas, Langs.name(getContext(), script), Fonts.DEFAULT, rowH * 0.25f, r1.width() * 0.9f, cx, cy, blend(cText, cKey, 0.55f));
                break;
            case Key.TO_SYMBOLS:
            case Key.TO_MORE:
                drawLabel(canvas, k.label, Fonts.DEFAULT, rowH * 0.28f, r1.width() * 0.85f, cx, cy, cKeyStrongText);
                break;
            case Key.TO_LETTERS:
                drawLabel(canvas, k.label, k.font, rowH * 0.34f, r1.width() * 0.85f, cx, cy, cKeyStrongText);
                break;
            case Key.TO_WORDS:
                drawLabel(canvas, k.label, k.font, rowH * 0.36f, r1.width() * 0.7f, cx, cy + rowH * 0.07f, cKeyStrongText);
                if (k.hint != null) {
                    text.setTypeface(Typeface.DEFAULT);
                    text.setTextSize(rowH * 0.2f);
                    text.setColor(cKeyStrongText);
                    text.setTextAlign(Paint.Align.RIGHT);
                    text.getFontMetrics(fm);
                    canvas.drawText(k.hint, r1.right - 3 * dp, r1.top - fm.ascent + 1.5f * dp, text);
                }
                break;
            case Key.BACKSPACE:
                drawBackspace(canvas, cx, cy, icon, cText);
                break;
            case Key.ENTER:
                drawEnter(canvas, cx, cy, icon, cAccentText);
                break;
            case Key.GLOBE:
                drawGlobe(canvas, cx, cy, icon, cText);
                break;
            default:
                break;
        }
    }

    private void drawLabel(Canvas canvas, String s, int font, float size, float maxW, float cx, float cy, int color) {
        if (s == null) return;
        text.setTypeface(Fonts.get(getContext(), font));
        text.setTextSize(size);
        text.setTextAlign(Paint.Align.CENTER);
        float w = text.measureText(s);
        if (w > maxW && w > 0) text.setTextSize(size * maxW / w);
        text.setColor(color);
        canvas.drawText(s, cx, baseline(text, cy), text);
    }

    private float baseline(Paint p, float centerY) {
        p.getFontMetrics(fm);
        return centerY - (fm.ascent + fm.descent) / 2f;
    }

    private void drawPreview(Canvas canvas, Key k) {
        float bw = Math.max(k.rect.width() * 1.5f, rowH * 1.0f);
        float bh = rowH * 1.35f;
        float left = clamp(k.rect.centerX() - bw / 2f, 2 * dp, getWidth() - bw - 2 * dp);
        float bottom = k.rect.top + rowH * 0.12f;
        float top = bottom - bh;
        if (top < 0) {
            top = 0;
            bottom = bh;
        }
        r1.set(left, top, left + bw, bottom);
        float rad = Math.min(10 * dp, bw * 0.22f);
        fill.setColor(cShadow);
        r2.set(r1.left - 0.5f * dp, r1.top, r1.right + 0.5f * dp, r1.bottom + 2 * dp);
        canvas.drawRoundRect(r2, rad, rad, fill);
        fill.setColor(cPreview);
        canvas.drawRoundRect(r1, rad, rad, fill);

        float glyphCy = k.hint != null ? r1.top + bh * 0.42f : r1.centerY();
        drawLabel(canvas, k.label, k.font, rowH * (k.font != Fonts.DEFAULT ? 0.82f : 0.7f), bw * 0.82f, r1.centerX(), glyphCy, cText);
        if (k.hint != null) {
            drawLabel(canvas, k.hint, Fonts.DEFAULT, rowH * 0.3f, bw * 0.9f, r1.centerX(), r1.bottom - bh * 0.17f, cHint);
        }
    }

    // ---------------------------------------------------------------- icons

    private void stroke(int color, float size) {
        line.setColor(color);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Math.max(1.5f * dp, size * 0.1f));
    }

    private void drawBackspace(Canvas c, float cx, float cy, float s, int color) {
        stroke(color, s);
        path.reset();
        path.moveTo(cx - s * 0.75f, cy);
        path.lineTo(cx - s * 0.35f, cy - s * 0.42f);
        path.lineTo(cx + s * 0.72f, cy - s * 0.42f);
        path.lineTo(cx + s * 0.72f, cy + s * 0.42f);
        path.lineTo(cx - s * 0.35f, cy + s * 0.42f);
        path.close();
        c.drawPath(path, line);
        float x0 = cx + s * 0.2f, d = s * 0.17f;
        c.drawLine(x0 - d, cy - d, x0 + d, cy + d, line);
        c.drawLine(x0 - d, cy + d, x0 + d, cy - d, line);
    }

    private void drawEnter(Canvas c, float cx, float cy, float s, int color) {
        stroke(color, s);
        path.reset();
        switch (enterIcon) {
            case ENTER_SEND:
                fill.setColor(color);
                path.moveTo(cx - s * 0.6f, cy - s * 0.55f);
                path.lineTo(cx + s * 0.65f, cy);
                path.lineTo(cx - s * 0.6f, cy + s * 0.55f);
                path.lineTo(cx - s * 0.38f, cy);
                path.close();
                c.drawPath(path, fill);
                return;
            case ENTER_SEARCH:
                c.drawCircle(cx - s * 0.12f, cy - s * 0.12f, s * 0.36f, line);
                c.drawLine(cx + s * 0.15f, cy + s * 0.15f, cx + s * 0.55f, cy + s * 0.55f, line);
                return;
            case ENTER_DONE:
                path.moveTo(cx - s * 0.55f, cy);
                path.lineTo(cx - s * 0.15f, cy + s * 0.4f);
                path.lineTo(cx + s * 0.6f, cy - s * 0.42f);
                c.drawPath(path, line);
                return;
            case ENTER_GO:
                c.drawLine(cx - s * 0.6f, cy, cx + s * 0.6f, cy, line);
                path.moveTo(cx + s * 0.22f, cy - s * 0.38f);
                path.lineTo(cx + s * 0.6f, cy);
                path.lineTo(cx + s * 0.22f, cy + s * 0.38f);
                c.drawPath(path, line);
                return;
            default:
                path.moveTo(cx + s * 0.6f, cy - s * 0.5f);
                path.lineTo(cx + s * 0.6f, cy + s * 0.15f);
                path.lineTo(cx - s * 0.6f, cy + s * 0.15f);
                c.drawPath(path, line);
                path.reset();
                path.moveTo(cx - s * 0.3f, cy - s * 0.15f);
                path.lineTo(cx - s * 0.6f, cy + s * 0.15f);
                path.lineTo(cx - s * 0.3f, cy + s * 0.45f);
                c.drawPath(path, line);
        }
    }

    private void drawGlobe(Canvas c, float cx, float cy, float s, int color) {
        stroke(color, s);
        line.setStrokeWidth(Math.max(1.2f * dp, s * 0.08f));
        float r = s * 0.55f;
        c.drawCircle(cx, cy, r, line);
        r2.set(cx - r * 0.45f, cy - r, cx + r * 0.45f, cy + r);
        c.drawOval(r2, line);
        c.drawLine(cx - r, cy, cx + r, cy, line);
    }

    // ---------------------------------------------------------------- touch

    @Override public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        int index = e.getActionIndex();
        if (menuOpen && handleMenuTouch(e, action, index)) return true;
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                int id = e.getPointerId(index);
                float x = e.getX(index), y = e.getY(index);
                if (y < stripH) {
                    stripPointer = id;
                    stripZone = zoneAt(x);
                    if (stripZone != ZONE_NONE) listener.onPress(null);
                    invalidate();
                    return true;
                }
                // A second finger came down: the first key is done (fast two-thumb typing).
                if (activeKey != null) finishActive(true);
                Key k = keyAt(x, y);
                if (k == null) return true;
                activePointer = id;
                activeKey = k;
                longFired = false;
                listener.onPress(k);
                if (k.type == Key.BACKSPACE) {
                    listener.onBackspace();
                    handler.postDelayed(repeat, REPEAT_START_MS);
                } else if (k.type == Key.SPACE || k.type == Key.GLOBE) {
                    handler.postDelayed(longPress, LONG_PRESS_MS);
                }
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_MOVE: {
                if (activeKey == null || longFired) return true;
                if (activeKey.type != Key.CHAR) return true;
                int i = e.findPointerIndex(activePointer);
                if (i < 0) return true;
                Key k = keyAt(e.getX(i), e.getY(i));
                // Sliding to a neighbour letter before lifting types the neighbour instead.
                if (k != null && k != activeKey && k.type == Key.CHAR) {
                    activeKey = k;
                    invalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                int id = e.getPointerId(index);
                if (id == activePointer) finishActive(true);
                if (id == stripPointer) {
                    int zone = zoneAt(e.getX(index));
                    if (e.getY(index) <= stripH * 1.5f && zone == stripZone) performZone(zone);
                    stripPointer = -1;
                    stripZone = ZONE_NONE;
                    invalidate();
                }
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                cancelTouch();
                return true;
            default:
                return true;
        }
    }

    /** Touches while the language list is open. Returns false to let the toolbar handle the touch. */
    private boolean handleMenuTouch(MotionEvent e, int action, int index) {
        float x = e.getX(index), y = e.getY(index);
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN:
                menuHeldOpen = false;
                if (y < stripH) return false;
                menuPressed = menuItemAt(x, y);
                if (menuPressed >= 0) listener.onPress(null);
                invalidate();
                return true;
            case MotionEvent.ACTION_MOVE:
                if (menuHeldOpen) return true;
                int i = menuItemAt(e.getX(0), e.getY(0));
                if (i != menuPressed) {
                    menuPressed = i;
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP: {
                if (menuHeldOpen) {
                    menuHeldOpen = false;
                    handler.removeCallbacks(longPress);
                    activeKey = null;
                    activePointer = -1;
                    longFired = false;
                    return true;
                }
                if (stripPointer >= 0) return false;
                int item = menuItemAt(x, y);
                if (item >= 0 && item == menuPressed) performMenu(item);
                else if (!menuCard.contains(x, y)) closeMenu();
                menuPressed = -1;
                invalidate();
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                menuPressed = -1;
                menuHeldOpen = false;
                invalidate();
                return true;
            default:
                return true;
        }
    }

    private void finishActive(boolean commit) {
        handler.removeCallbacks(repeat);
        handler.removeCallbacks(longPress);
        Key k = activeKey;
        boolean fired = longFired;
        activeKey = null;
        activePointer = -1;
        longFired = false;
        if (commit && k != null && !fired && k.type != Key.BACKSPACE) listener.onKey(k);
        invalidate();
    }

    private void cancelTouch() {
        finishActive(false);
        stripPointer = -1;
        stripZone = ZONE_NONE;
    }

    @Override protected void onDetachedFromWindow() {
        cancelTouch();
        super.onDetachedFromWindow();
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility != VISIBLE) cancelTouch();
    }

    private void performZone(int zone) {
        switch (zone) {
            case ZONE_HIDE: listener.onHide(); break;
            case ZONE_LANG:
                if (menuOpen) closeMenu();
                else openMenu();
                break;
            case ZONE_SETTINGS: listener.onSettings(null); break;
            default: break;
        }
    }

    private int zoneAt(float x) {
        for (int i = 0; i < zones.length; i++) {
            if (x >= zones[i].left && x < zones[i].right) return i;
        }
        return ZONE_NONE;
    }

    /** The key under (x, y); in a gap or at a row's edge, the nearest key in that row. */
    private Key keyAt(float x, float y) {
        if (rows.isEmpty()) return null;
        int r = (int) ((y - stripH) / rowH);
        if (r < 0) r = 0;
        if (r >= rows.size()) r = rows.size() - 1;
        Key best = null;
        float bestDist = Float.MAX_VALUE;
        for (Key k : rows.get(r)) {
            if (x >= k.rect.left && x < k.rect.right) return k;
            float d = Math.min(Math.abs(x - k.rect.left), Math.abs(x - k.rect.right));
            if (d < bestDist) {
                bestDist = d;
                best = k;
            }
        }
        return best;
    }

    private static float clamp(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}
