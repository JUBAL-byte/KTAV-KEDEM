package app.jubal.ktavkedem;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Simple line icons for the settings list, in the spirit of the Material icons Gboard uses. */
final class Icon extends View {
    static final int LANGUAGES = 0;
    static final int PREFERENCES = 1;
    static final int THEME = 2;
    static final int LETTERS = 3;
    static final int NUMBERS = 4;
    static final int HELP = 5;
    static final int ABOUT = 6;
    static final int BACK = 7;
    static final int REMOVE = 8;
    static final int ADD = 9;
    static final int KEYBOARD = 10;

    private final int type;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF r = new RectF();

    Icon(Context c, int type, int color) {
        super(c);
        this.type = type;
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
    }

    @Override protected void onDraw(Canvas c) {
        float s = Math.min(getWidth(), getHeight());
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float u = s / 24f;  // Material icons are drawn on a 24-unit grid
        p.setStrokeWidth(2f * u);
        p.setStyle(Paint.Style.STROKE);
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        switch (type) {
            case LANGUAGES:
                c.drawCircle(cx, cy, 9 * u, p);
                r.set(cx - 4 * u, cy - 9 * u, cx + 4 * u, cy + 9 * u);
                c.drawOval(r, p);
                c.drawLine(cx - 9 * u, cy - 3 * u, cx + 9 * u, cy - 3 * u, p);
                c.drawLine(cx - 9 * u, cy + 3 * u, cx + 9 * u, cy + 3 * u, p);
                break;
            case PREFERENCES:
                for (int i = -1; i <= 1; i++) {
                    float y = cy + i * 6 * u;
                    c.drawLine(cx - 9 * u, y, cx + 9 * u, y, p);
                    float k = cx + (i == 0 ? 4 : -4) * u;
                    p.setStyle(Paint.Style.FILL);
                    c.drawCircle(k, y, 2.6f * u, p);
                    p.setStyle(Paint.Style.STROKE);
                }
                break;
            case THEME:
                c.drawCircle(cx, cy, 9 * u, p);
                p.setStyle(Paint.Style.FILL);
                r.set(cx - 9 * u, cy - 9 * u, cx + 9 * u, cy + 9 * u);
                c.drawArc(r, 90, 180, true, p);
                break;
            case LETTERS:
                // The Phoenician alef.
                Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
                t.setColor(p.getColor());
                t.setTypeface(Fonts.get(getContext(), Fonts.PALEO));
                t.setTextSize(19 * u);
                t.setTextAlign(Paint.Align.CENTER);
                Paint.FontMetrics fm = t.getFontMetrics();
                c.drawText(Scripts.cp(0x10900), cx, cy - (fm.ascent + fm.descent) / 2f, t);
                break;
            case NUMBERS:
                c.drawLine(cx - 3 * u, cy - 8 * u, cx - 5 * u, cy + 8 * u, p);
                c.drawLine(cx + 5 * u, cy - 8 * u, cx + 3 * u, cy + 8 * u, p);
                c.drawLine(cx - 8 * u, cy - 3 * u, cx + 8 * u, cy - 3 * u, p);
                c.drawLine(cx - 8 * u, cy + 3 * u, cx + 8 * u, cy + 3 * u, p);
                break;
            case HELP:
                c.drawCircle(cx, cy, 9 * u, p);
                path.reset();
                r.set(cx - 3 * u, cy - 6 * u, cx + 3 * u, cy);
                path.addArc(r, 180, 270);
                path.lineTo(cx, cy + 2 * u);
                c.drawPath(path, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(cx, cy + 5 * u, 1.3f * u, p);
                break;
            case ABOUT:
                c.drawCircle(cx, cy, 9 * u, p);
                c.drawLine(cx, cy - 1 * u, cx, cy + 5 * u, p);
                p.setStyle(Paint.Style.FILL);
                c.drawCircle(cx, cy - 4.5f * u, 1.3f * u, p);
                break;
            case BACK: {
                // Points to where the page came from: right in Hebrew, left otherwise.
                float d = rtl ? -1 : 1;
                c.drawLine(cx + 8 * u * d, cy, cx - 8 * u * d, cy, p);
                path.reset();
                path.moveTo(cx - 1 * u * d, cy - 7 * u);
                path.lineTo(cx - 8 * u * d, cy);
                path.lineTo(cx - 1 * u * d, cy + 7 * u);
                c.drawPath(path, p);
                break;
            }
            case REMOVE:
                c.drawLine(cx - 6 * u, cy - 6 * u, cx + 6 * u, cy + 6 * u, p);
                c.drawLine(cx - 6 * u, cy + 6 * u, cx + 6 * u, cy - 6 * u, p);
                break;
            case ADD:
                c.drawLine(cx, cy - 7 * u, cx, cy + 7 * u, p);
                c.drawLine(cx - 7 * u, cy, cx + 7 * u, cy, p);
                break;
            case KEYBOARD:
                r.set(cx - 10 * u, cy - 7 * u, cx + 10 * u, cy + 7 * u);
                c.drawRoundRect(r, 2 * u, 2 * u, p);
                p.setStyle(Paint.Style.FILL);
                for (int row = 0; row < 2; row++) {
                    for (int i = 0; i < 4; i++) {
                        c.drawCircle(cx - 6 * u + i * 4 * u, cy - 3 * u + row * 3.5f * u, 1f * u, p);
                    }
                }
                p.setStyle(Paint.Style.STROKE);
                c.drawLine(cx - 4 * u, cy + 4 * u, cx + 4 * u, cy + 4 * u, p);
                break;
            default:
                break;
        }
    }
}
