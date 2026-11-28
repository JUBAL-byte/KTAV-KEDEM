package app.jubal.ktavkedem;

import android.graphics.RectF;

/** One key on the keyboard. */
final class Key {
    static final int CHAR = 0;
    static final int BACKSPACE = 1;
    static final int ENTER = 2;
    static final int SPACE = 3;
    static final int TO_SYMBOLS = 4;
    static final int TO_LETTERS = 5;
    static final int GLOBE = 6;
    static final int TO_MORE = 7;
    static final int TO_WORDS = 8;

    final int type;
    /** What the key types (CHAR keys). */
    final String text;
    /** What is drawn on the key. */
    final String label;
    /** Small text in the corner, or null. */
    final String hint;
    /** Fonts.DEFAULT / PALEO / UGARITIC, for the label. */
    final int font;
    /** Width, where a row of ten letters is ten units. */
    final float units;

    final RectF rect = new RectF();

    static final int TONE_LETTER = 0;
    static final int TONE_FUNCTION = 1;
    static final int TONE_STRONG = 2;
    /** Key colour, as in Gboard: letters, function keys (and the bottom row's punctuation), and ?123. */
    int tone;

    Key(int type, String text, String label, String hint, int font, float units) {
        this.type = type;
        this.text = text;
        this.label = label;
        this.hint = hint;
        this.font = font;
        this.units = units;
        if (type == TO_SYMBOLS || type == TO_LETTERS || type == TO_MORE || type == TO_WORDS) tone = TONE_STRONG;
        else if (type != CHAR && type != SPACE) tone = TONE_FUNCTION;
    }

    Key tone(int t) {
        tone = t;
        return this;
    }

    static Key letter(String text, String hint, int font) {
        return new Key(CHAR, text, text, hint, font, 1f);
    }

    static Key special(int type, String label, int font, float units) {
        return new Key(type, null, label, null, font, units);
    }

    boolean isFunction() {
        return type != CHAR && type != SPACE;
    }

    boolean isTinted() {
        return tone != TONE_LETTER;
    }

    /** A short name for the key, used by the automatic emulator check to find it. */
    String id() {
        switch (type) {
            case CHAR: return "cp" + Integer.toHexString(text.codePointAt(0)).toUpperCase(java.util.Locale.ROOT);
            case BACKSPACE: return "del";
            case ENTER: return "enter";
            case SPACE: return "space";
            case TO_SYMBOLS: return "sym";
            case TO_LETTERS: return "abc";
            case GLOBE: return "globe";
            case TO_MORE: return "more";
            case TO_WORDS: return "words";
            default: return "key";
        }
    }
}
