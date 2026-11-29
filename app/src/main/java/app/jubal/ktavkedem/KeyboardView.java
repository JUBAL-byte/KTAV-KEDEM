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
 * Top: a strip with the two scripts, a "hide" arrow and a settings gear. Below: four rows of keys.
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
    private static final int ZONE_HIDE = 0;
    private static final int ZONE_UGARITIC = 1;
    private static final int ZONE_PALEO = 2;
    private static final int ZONE_SETTINGS = 3;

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
    /** The languages turned on in the phone's settings: only these get a tab. */
    private List<String> langs = java.util.Arrays.asList(Langs.ALL);

    private float rowH;
    private float stripH;
    private float bottomPad;
    private final RectF[] zones = {new RectF(), new RectF(), new RectF(), new RectF()};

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
            if (activeKey != null && (activeKey.type == Key.SPACE || activeKey.type == Key.GLOBE)) {
                longFired = true;
                listener.onPicker();
                invalidate();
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

    /** Since when a language switch has been waiting to be drawn (logged in the emulator check). */
    private long switchSince;

    void markSwitch(long since) {
        switchSince = since;
    }

    void setLanguages(List<String> on) {
        langs = on == null || on.isEmpty() ? java.util.Arrays.asList(Langs.ALL) : on;
        if (getWidth() > 0) layoutKeys(getWidth());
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
        if (langs.size() == 1) {
            // One language on: one tab, in the middle.
            boolean paleoOnly = Scripts.PALEO.equals(langs.get(0));
            zones[paleoOnly ? ZONE_PALEO : ZONE_UGARITIC].set(w * 0.3f, 0, w * 0.7f, stripH);
            zones[paleoOnly ? ZONE_UGARITIC : ZONE_PALEO].setEmpty();
        } else {
            zones[ZONE_UGARITIC].set(w * 0.13f, 0, w * 0.5f, stripH);
            zones[ZONE_PALEO].set(w * 0.5f, 0, w * 0.87f, stripH);
        }
        zones[ZONE_HIDE].set(w * 0.87f, 0, w, stripH);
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
        String[] names = {"hide", "tab-ugaritic", "tab-paleo", "settings"};
        for (int i = 0; i < zones.length; i++) {
            Log.i(TAG, "key id=" + names[i] + " x=" + (int) (loc[0] + zones[i].centerX())
                    + " y=" + (int) (loc[1] + zones[i].centerY()) + " ");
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
        if (switchSince != 0) {
            if (values != null && values.demo) {
                Log.i("KedemTiming", "switch-to-draw ms=" + (android.os.SystemClock.uptimeMillis() - switchSince));
            }
            switchSince = 0;
        }
    }

    private void drawStrip(Canvas canvas) {
        boolean paleo = !Scripts.UGARITIC.equals(script);
        if (!zones[ZONE_PALEO].isEmpty()) {
            drawTab(canvas, zones[ZONE_PALEO], paleo, Scripts.cp(0x10900), Fonts.PALEO, Langs.base(getContext(), Scripts.PALEO));
        }
        if (!zones[ZONE_UGARITIC].isEmpty()) {
            drawTab(canvas, zones[ZONE_UGARITIC], !paleo, Scripts.cp(0x10380), Fonts.UGARITIC, Langs.base(getContext(), Scripts.UGARITIC));
        }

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

    private void drawTab(Canvas canvas, RectF zone, boolean selected, String glyph, int font, String label) {
        float padX = 4 * dp;
        float padY = stripH * 0.14f;
        r1.set(zone.left + padX, zone.top + padY, zone.right - padX, zone.bottom - padY);
        if (selected) {
            fill.setColor(cPill);
            float rad = r1.height() / 2f;
            canvas.drawRoundRect(r1, rad, rad, fill);
        }
        int color = selected ? cPillText : cIcon;

        text.setTypeface(Fonts.get(getContext(), font));
        text.setTextSize(stripH * 0.46f);
        text.setTextAlign(Paint.Align.LEFT);
        float glyphW = text.measureText(glyph);

        labelPaint.setTypeface(selected ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        labelPaint.setTextAlign(Paint.Align.LEFT);
        labelPaint.setTextSize(stripH * 0.34f);
        float labelW = labelPaint.measureText(label);
        float gap = 5 * dp;

        float total = glyphW + gap + labelW;
        float maxW = r1.width() - 8 * dp;
        if (total > maxW) {
            float k = maxW / total;
            text.setTextSize(text.getTextSize() * k);
            labelPaint.setTextSize(labelPaint.getTextSize() * k);
            glyphW = text.measureText(glyph);
            labelW = labelPaint.measureText(label);
            gap *= k;
            total = glyphW + gap + labelW;
        }
        float x = r1.centerX() - total / 2f;
        // Hebrew reads right to left: the label on the left, the sample letter on its right.
        labelPaint.setColor(color);
        canvas.drawText(label, x, baseline(labelPaint, r1.centerY()), labelPaint);
        text.setColor(color);
        canvas.drawText(glyph, x + labelW + gap, baseline(text, r1.centerY()), text);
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
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                int id = e.getPointerId(index);
                float x = e.getX(index), y = e.getY(index);
                if (y < stripH) {
                    stripPointer = id;
                    stripZone = zoneAt(x);
                    if (stripZone != ZONE_NONE) listener.onPress(null);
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
            case ZONE_PALEO: listener.onScript(Scripts.PALEO); break;
            case ZONE_UGARITIC: listener.onScript(Scripts.UGARITIC); break;
            case ZONE_SETTINGS: listener.onSettings(null); break;
            default: break;
        }
    }

    private int zoneAt(float x) {
        for (int i = 0; i < zones.length; i++) {
            if (!zones[i].isEmpty() && x >= zones[i].left && x < zones[i].right) return i;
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
