package app.jubal.ktavkedem;

/** The letters of the two scripts and how they line up with Hebrew and Latin. */
final class Scripts {
    private Scripts() {}

    static final String PALEO = "paleo";
    static final String UGARITIC = "ugaritic";

    // ---- Paleo-Hebrew (כתב דעץ). Unicode encodes it in the Phoenician block, in alef-bet order.

    static final String HEBREW_ALEFBET = "אבגדהוזחטיכלמנסעפצקרשת";
    static final int PALEO_FIRST = 0x10900;
    static final int PALEO_WORD_SEPARATOR = 0x1091F;
    /** Phoenician numerals: 1, 2, 3, 10, 20, 100. */
    static final int[] PALEO_NUMBERS = {0x10916, 0x1091A, 0x1091B, 0x10917, 0x10918, 0x10919};
    static final String[] PALEO_NUMBER_VALUES = {"1", "2", "3", "10", "20", "100"};

    /** The Paleo-Hebrew letter for a Hebrew letter (final forms give the same letter), or -1. */
    static int paleoFor(char hebrew) {
        int i = HEBREW_ALEFBET.indexOf(baseForm(hebrew));
        return i < 0 ? -1 : PALEO_FIRST + i;
    }

    static char baseForm(char c) {
        switch (c) {
            case 'ך': return 'כ';
            case 'ם': return 'מ';
            case 'ן': return 'נ';
            case 'ף': return 'פ';
            case 'ץ': return 'צ';
            default: return c;
        }
    }

    // ---- Ugaritic cuneiform. 30 letters, encoded in the order of the Ugaritic abecedary.

    static final int UGARITIC_FIRST = 0x10380;
    static final int UGARITIC_WORD_DIVIDER = 0x1039F;
    static final int UGARITIC_COUNT = 30;

    /** Standard transliteration. */
    static final String[] UGARITIC_LATIN = {
        "ʾa", "b", "g", "ḫ", "d", "h", "w", "z", "ḥ", "ṭ",
        "y", "k", "š", "l", "m", "ḏ", "n", "ẓ", "s", "ʿ",
        "p", "ṣ", "q", "r", "ṯ", "ġ", "t", "ʾi", "ʾu", "s̀"
    };

    /** The sound in Hebrew letters (with a geresh for sounds Hebrew lost, as for Arabic: ח׳ = kh). */
    static final String[] UGARITIC_HEBREW = {
        "אַ", "ב", "ג", "ח׳", "ד", "ה", "ו", "ז", "ח", "ט",
        "י", "כ", "ש", "ל", "מ", "ד׳", "נ", "ט׳", "ס", "ע",
        "פ", "צ", "ק", "ר", "ת׳", "ע׳", "ת", "אִ", "אֻ", "ס₂"
    };

    /** For the letters whose sound Hebrew lost: the Hebrew letter that took their place. */
    static final String[] UGARITIC_COGNATE = {
        null, null, null, "ח", null, null, null, null, null, null,
        null, null, null, null, null, "ז", null, "צ", null, null,
        null, null, null, null, "ש", "ע", null, null, null, "ס"
    };

    // ---- Numbers

    /**
     * Canaanite (Phoenician) numerals, as in the inscriptions: strokes for 1-9 in groups of three
     * (largest group first), and signs for 10, 20 and 100. Index i is the number i+1 for 1-9.
     */
    static final String[] PALEO_UNITS = {
        s(0x10916), s(0x1091A), s(0x1091B),
        s(0x1091B, 0x10916), s(0x1091B, 0x1091A), s(0x1091B, 0x1091B),
        s(0x1091B, 0x1091B, 0x10916), s(0x1091B, 0x1091B, 0x1091A), s(0x1091B, 0x1091B, 0x1091B)
    };
    static final String PALEO_TEN = s(0x10917);
    static final String PALEO_TWENTY = s(0x10918);
    static final String PALEO_HUNDRED = s(0x10919);

    /**
     * Ugaritic scribes mostly spelled numbers out as words; in administrative tablets they
     * sometimes used the Mesopotamian number wedges. Both are offered.
     */
    static final int[] WEDGE_UNITS = {0x12415, 0x12416, 0x12417, 0x12418, 0x12419, 0x1241A, 0x1241B, 0x1241C, 0x1241D};
    /** 10, 20, 30, 40, 50. */
    static final int[] WEDGE_TENS = {0x1230B, 0x12399, 0x1230D, 0x1240F, 0x12410};

    /** Ugaritic number words: 1-10, then 20, 100, 1000. */
    static final String[] UGARITIC_NUMBER_WORDS = {
        u("ʾa", "ḥ", "d"), u("ṯ", "n"), u("ṯ", "l", "ṯ"), u("ʾa", "r", "b", "ʿ"), u("ḫ", "m", "š"),
        u("ṯ", "ṯ"), u("š", "b", "ʿ"), u("ṯ", "m", "n"), u("t", "š", "ʿ"), u("ʿ", "š", "r"),
        u("ʿ", "š", "r", "m"), u("m", "ʾi", "t"), u("ʾa", "l", "p")
    };
    static final String[] UGARITIC_NUMBER_VALUES = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "20", "100", "1000"};

    private static String s(int... codePoints) {
        StringBuilder b = new StringBuilder();
        for (int c : codePoints) b.appendCodePoint(c);
        return b.toString();
    }

    /** A word in Ugaritic letters, from its transliteration letter by letter. */
    private static String u(String... latin) {
        StringBuilder b = new StringBuilder();
        for (String l : latin) {
            for (int i = 0; i < UGARITIC_LATIN.length; i++) {
                if (UGARITIC_LATIN[i].equals(l)) {
                    b.appendCodePoint(UGARITIC_FIRST + i);
                    break;
                }
            }
        }
        return b.toString();
    }

    static String cp(int codePoint) {
        return new String(Character.toChars(codePoint));
    }
}
