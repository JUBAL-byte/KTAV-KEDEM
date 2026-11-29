package app.jubal.ktavkedem;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The key layouts, arranged like Gboard: letters, symbols (?123) and more symbols (=\<). */
final class Layouts {
    private Layouts() {}

    static final int LETTERS = 0;
    static final int SYMBOLS = 1;
    static final int MORE = 2;
    static final int WORDS = 3;

    /**
     * The Hebrew keyboard's rows, so Hebrew typing habits carry over, without the final forms
     * (ך ם ן ף ץ), which the Phoenician script does not have: 6 + 8 + 8 letters, eight columns.
     */
    private static final String[] PALEO_ROWS = {"קראטופ", "שדגכעיחל", "זסבהנמצת"};

    static List<List<Key>> build(String script, int page, Prefs.Values v) {
        boolean paleo = !Scripts.UGARITIC.equals(script);
        if (page == SYMBOLS || (page == WORDS && paleo)) return paleo ? paleoSymbols() : ugariticSymbols();
        if (page == MORE) return more(script);
        if (page == WORDS) return ugariticWords();
        return paleo ? paleo(v) : ugaritic(v);
    }

    // ---------------------------------------------------------------- letters

    private static List<List<Key>> paleo(Prefs.Values v) {
        List<List<Key>> rows = new ArrayList<>();
        for (int r = 0; r < PALEO_ROWS.length; r++) {
            List<Key> row = new ArrayList<>();
            String letters = PALEO_ROWS[r];
            for (int i = 0; i < letters.length(); i++) {
                char h = letters.charAt(i);
                String g = Scripts.cp(Scripts.paleoFor(h));
                row.add(Key.letter(g, v.paleoHints ? String.valueOf(h) : null, Fonts.PALEO));
            }
            if (r == 0) row.add(Key.special(Key.BACKSPACE, null, Fonts.DEFAULT, 2f));
            rows.add(row);
        }
        rows.add(Arrays.asList(
                Key.special(Key.TO_SYMBOLS, "?123", Fonts.DEFAULT, 1.25f),
                Key.letter(Scripts.cp(Scripts.PALEO_WORD_SEPARATOR), null, Fonts.PALEO).tone(Key.TONE_FUNCTION),
                Key.special(Key.GLOBE, null, Fonts.DEFAULT, 1f),
                Key.special(Key.SPACE, null, Fonts.DEFAULT, 2.5f),
                Key.letter(".", null, Fonts.DEFAULT).tone(Key.TONE_FUNCTION),
                Key.special(Key.ENTER, null, Fonts.DEFAULT, 1.25f)));
        return rows;
    }

    /** 11 + 11 + 8 letters in the order of the Ugaritic abecedary (rows like Gboard's Russian). */
    private static List<List<Key>> ugaritic(Prefs.Values v) {
        List<List<Key>> rows = new ArrayList<>();
        rows.add(ugariticRow(0, 11, v));
        rows.add(ugariticRow(11, 22, v));
        List<Key> third = new ArrayList<>();
        third.add(new Key(Key.CHAR, Scripts.cp(Scripts.UGARITIC_WORD_DIVIDER), Scripts.cp(Scripts.UGARITIC_WORD_DIVIDER),
                null, Fonts.UGARITIC, 1.5f).tone(Key.TONE_FUNCTION));
        third.addAll(ugariticRow(22, 30, v));
        third.add(Key.special(Key.BACKSPACE, null, Fonts.DEFAULT, 1.5f));
        rows.add(third);
        rows.add(Arrays.asList(
                Key.special(Key.TO_SYMBOLS, "?123", Fonts.DEFAULT, 1.5f),
                Key.letter(",", null, Fonts.DEFAULT).tone(Key.TONE_FUNCTION),
                Key.special(Key.GLOBE, null, Fonts.DEFAULT, 1f),
                Key.special(Key.SPACE, null, Fonts.DEFAULT, 5f),
                Key.letter(".", null, Fonts.DEFAULT).tone(Key.TONE_FUNCTION),
                Key.special(Key.ENTER, null, Fonts.DEFAULT, 1.5f)));
        return rows;
    }

    private static List<Key> ugariticRow(int from, int to, Prefs.Values v) {
        List<Key> row = new ArrayList<>();
        for (int i = from; i < to; i++) {
            String hint = null;
            if (Prefs.HINTS_LATIN.equals(v.ugariticHints)) hint = Scripts.UGARITIC_LATIN[i];
            else if (Prefs.HINTS_HEBREW.equals(v.ugariticHints)) hint = Scripts.UGARITIC_HEBREW[i];
            row.add(Key.letter(Scripts.cp(Scripts.UGARITIC_FIRST + i), hint, Fonts.UGARITIC));
        }
        return row;
    }

    // ---------------------------------------------------------------- symbols (?123): ancient numbers

    private static List<List<Key>> paleoSymbols() {
        List<List<Key>> rows = new ArrayList<>();
        List<Key> units = new ArrayList<>();
        for (int i = 0; i < 9; i++) units.add(Key.letter(Scripts.PALEO_UNITS[i], String.valueOf(i + 1), Fonts.PALEO));
        units.add(Key.letter(Scripts.PALEO_TEN, "10", Fonts.PALEO));
        rows.add(units);

        List<Key> second = new ArrayList<>();
        second.add(Key.letter(Scripts.PALEO_TWENTY, "20", Fonts.PALEO));
        second.add(Key.letter(Scripts.PALEO_HUNDRED, "100", Fonts.PALEO));
        second.addAll(plain("@", "#", "₪", "&", "-", "(", ")", "/"));
        rows.add(second);

        rows.add(symbolsThird());
        rows.add(symbolsBottom(Scripts.PALEO));
        return rows;
    }

    private static List<List<Key>> ugariticSymbols() {
        List<List<Key>> rows = new ArrayList<>();
        List<Key> units = new ArrayList<>();
        for (int i = 0; i < 9; i++) units.add(Key.letter(Scripts.cp(Scripts.WEDGE_UNITS[i]), String.valueOf(i + 1), Fonts.CUNEIFORM));
        units.add(Key.letter(Scripts.cp(Scripts.WEDGE_TENS[0]), "10", Fonts.CUNEIFORM));
        rows.add(units);

        List<Key> second = new ArrayList<>();
        for (int i = 1; i < Scripts.WEDGE_TENS.length; i++) {
            second.add(Key.letter(Scripts.cp(Scripts.WEDGE_TENS[i]), String.valueOf((i + 1) * 10), Fonts.CUNEIFORM));
        }
        second.add(new Key(Key.TO_WORDS, null, Scripts.UGARITIC_NUMBER_WORDS[0], "מילים", Fonts.UGARITIC, 2f));
        second.addAll(plain("&", "-", "(", ")"));
        rows.add(second);

        rows.add(symbolsThird());
        rows.add(symbolsBottom(Scripts.UGARITIC));
        return rows;
    }

    private static List<Key> symbolsThird() {
        List<Key> row = new ArrayList<>();
        row.add(Key.special(Key.TO_MORE, "=\\<", Fonts.DEFAULT, 1.5f));
        row.addAll(plain("*", "\"", "'", ":", ";", "!", "?"));
        row.add(Key.special(Key.BACKSPACE, null, Fonts.DEFAULT, 1.5f));
        return row;
    }

    // ---------------------------------------------------------------- more symbols (=\<): ordinary digits

    private static List<List<Key>> more(String script) {
        List<List<Key>> rows = new ArrayList<>();
        rows.add(plain("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"));
        rows.add(plain("~", "`", "|", "•", "÷", "×", "=", "{", "}", "\\"));
        List<Key> third = new ArrayList<>();
        third.add(Key.special(Key.TO_SYMBOLS, "?123", Fonts.DEFAULT, 1.5f));
        third.addAll(plain("%", "€", "$", "^", "°", "[", "]"));
        third.add(Key.special(Key.BACKSPACE, null, Fonts.DEFAULT, 1.5f));
        rows.add(third);
        rows.add(symbolsBottom(script));
        return rows;
    }

    // ---------------------------------------------------------------- Ugaritic number words

    /** How Ugaritic scribes usually wrote numbers: as words (ʾaḥd, ṯn, ṯlṯ…). */
    private static List<List<Key>> ugariticWords() {
        List<List<Key>> rows = new ArrayList<>();
        List<Key> first = new ArrayList<>();
        for (int i = 0; i < 5; i++) first.add(numberWord(i, 2f));
        rows.add(first);
        List<Key> second = new ArrayList<>();
        for (int i = 5; i < 10; i++) second.add(numberWord(i, 2f));
        rows.add(second);
        List<Key> third = new ArrayList<>();
        third.add(Key.special(Key.TO_SYMBOLS, "?123", Fonts.DEFAULT, 1.5f));
        for (int i = 10; i < 13; i++) third.add(numberWord(i, 2f));
        third.add(Key.special(Key.BACKSPACE, null, Fonts.DEFAULT, 2.5f));
        rows.add(third);
        rows.add(symbolsBottom(Scripts.UGARITIC));
        return rows;
    }

    private static Key numberWord(int i, float units) {
        String w = Scripts.UGARITIC_NUMBER_WORDS[i];
        return new Key(Key.CHAR, w, w, Scripts.UGARITIC_NUMBER_VALUES[i], Fonts.UGARITIC, units);
    }

    private static List<Key> symbolsBottom(String script) {
        boolean paleo = Scripts.PALEO.equals(script);
        String back = paleo ? Scripts.cp(0x10900) + Scripts.cp(0x10901) + Scripts.cp(0x10902)
                : Scripts.cp(0x10380) + Scripts.cp(0x10381) + Scripts.cp(0x10382);
        return Arrays.asList(
                Key.special(Key.TO_LETTERS, back, paleo ? Fonts.PALEO : Fonts.UGARITIC, 1.5f),
                Key.letter(",", null, Fonts.DEFAULT).tone(Key.TONE_FUNCTION),
                Key.special(Key.GLOBE, null, Fonts.DEFAULT, 1f),
                Key.special(Key.SPACE, null, Fonts.DEFAULT, 4f),
                Key.letter(".", null, Fonts.DEFAULT).tone(Key.TONE_FUNCTION),
                Key.special(Key.ENTER, null, Fonts.DEFAULT, 1.5f));
    }

    private static List<Key> plain(String... chars) {
        List<Key> row = new ArrayList<>();
        for (String c : chars) row.add(Key.letter(c, null, Fonts.DEFAULT));
        return row;
    }
}
