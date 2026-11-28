package app.jubal.ktavkedem;

import android.content.Context;
import android.graphics.Typeface;

/** The Noto fonts bundled in the app, so the keys always show the letters. */
final class Fonts {
    private Fonts() {}

    static final int DEFAULT = 0;
    static final int PALEO = 1;
    static final int UGARITIC = 2;
    static final int CUNEIFORM = 3;

    private static Typeface paleo;
    private static Typeface ugaritic;
    private static Typeface cuneiform;

    static synchronized Typeface get(Context c, int font) {
        if (font == PALEO) {
            if (paleo == null) paleo = load(c, "fonts/NotoSansPhoenician-Regular.ttf");
            return paleo;
        }
        if (font == UGARITIC) {
            if (ugaritic == null) ugaritic = load(c, "fonts/NotoSansUgaritic-Regular.ttf");
            return ugaritic;
        }
        if (font == CUNEIFORM) {
            if (cuneiform == null) cuneiform = load(c, "fonts/NotoSansCuneiform-Numbers.ttf");
            return cuneiform;
        }
        return Typeface.DEFAULT;
    }

    private static Typeface load(Context c, String path) {
        try {
            return Typeface.createFromAsset(c.getApplicationContext().getAssets(), path);
        } catch (RuntimeException e) {
            return Typeface.DEFAULT;
        }
    }
}
