package wenyanj.compiler.lexer;

import java.util.Map;

/**
 * 古典中文數字解析器（支援整數、小數「點」、文言傳統分數「又...分釐毫絲忽微」）。
 */
public final class ChineseNumberParser {
    private static final Map<Character, Integer> DIGITS = Map.ofEntries(
            Map.entry('零', 0), Map.entry('〇', 0),
            Map.entry('一', 1), Map.entry('二', 2), Map.entry('兩', 2),
            Map.entry('三', 3), Map.entry('四', 4), Map.entry('五', 5),
            Map.entry('六', 6), Map.entry('七', 7), Map.entry('八', 8),
            Map.entry('九', 9)
    );

    private static final Map<Character, Long> SMALL_UNITS = Map.of(
            '十', 10L,
            '百', 100L,
            '千', 1000L
    );

    private static final Map<Character, Long> BIG_UNITS = Map.of(
            '萬', 10_000L,
            '億', 100_000_000L,
            '兆', 1_000_000_000_000L
    );

    private static final Map<Character, Double> FRAC_UNITS = Map.of(
            '分', 1e-1,
            '釐', 1e-2,
            '厘', 1e-2,
            '毫', 1e-3,
            '絲', 1e-4,
            '忽', 1e-5,
            '微', 1e-6
    );

    private ChineseNumberParser() {}

    public static boolean isChineseNumStart(char c) {
        return DIGITS.containsKey(c) || SMALL_UNITS.containsKey(c) || BIG_UNITS.containsKey(c);
    }

    public static boolean isChineseIntChar(char c) {
        return DIGITS.containsKey(c) || SMALL_UNITS.containsKey(c) || BIG_UNITS.containsKey(c);
    }

    public static boolean isDigitChar(char c) {
        return DIGITS.containsKey(c);
    }

    public static boolean isFracUnit(char c) {
        return FRAC_UNITS.containsKey(c);
    }

    /**
     * 解析古典中文整數，如「三」「十」「十三」「二十五」「一百零八」「三萬五千」「二千零二十六」。
     */
    public static long parseInteger(String text) {
        if (text.isEmpty()) {
            throw new IllegalArgumentException("空數字");
        }
        // Check pure positional digit string like "二零二六"
        boolean allDigits = true;
        for (int i = 0; i < text.length(); i++) {
            if (!DIGITS.containsKey(text.charAt(i))) {
                allDigits = false;
                break;
            }
        }
        if (allDigits) {
            long val = 0;
            for (int i = 0; i < text.length(); i++) {
                val = val * 10 + DIGITS.get(text.charAt(i));
            }
            return val;
        }

        long total = 0;
        long section = 0;
        long currentDigit = 0;
        boolean hasDigit = false;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (DIGITS.containsKey(c)) {
                currentDigit = DIGITS.get(c);
                hasDigit = true;
            } else if (SMALL_UNITS.containsKey(c)) {
                long unit = SMALL_UNITS.get(c);
                long factor = hasDigit ? currentDigit : 1;
                section += factor * unit;
                currentDigit = 0;
                hasDigit = false;
            } else if (BIG_UNITS.containsKey(c)) {
                long unit = BIG_UNITS.get(c);
                if (hasDigit) {
                    section += currentDigit;
                    currentDigit = 0;
                    hasDigit = false;
                }
                long factor = (section == 0) ? 1 : section;
                total += factor * unit;
                section = 0;
            } else {
                throw new IllegalArgumentException("非中文數字字元：" + c);
            }
        }
        if (hasDigit) {
            section += currentDigit;
        }
        return total + section;
    }

    /**
     * 解析「點」後的小數部分，如「一四一五九」-> 0.14159。
     */
    public static double parseDotFraction(String digits) {
        double frac = 0.0;
        double scale = 0.1;
        for (int i = 0; i < digits.length(); i++) {
            Integer d = DIGITS.get(digits.charAt(i));
            if (d == null) {
                throw new IllegalArgumentException("小數點後非數字字元：" + digits.charAt(i));
            }
            frac += d * scale;
            scale *= 0.1;
        }
        return frac;
    }

    /**
     * 解析「又」後的傳統分數，如「一分四釐一毫五絲」-> 0.1415。
     */
    public static double parseTraditionalFraction(String text) {
        double frac = 0.0;
        int currentDigit = 0;
        boolean hasDigit = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (DIGITS.containsKey(c)) {
                currentDigit = DIGITS.get(c);
                hasDigit = true;
            } else if (FRAC_UNITS.containsKey(c)) {
                double unit = FRAC_UNITS.get(c);
                int factor = hasDigit ? currentDigit : 1;
                frac += factor * unit;
                currentDigit = 0;
                hasDigit = false;
            } else {
                throw new IllegalArgumentException("非傳統分數記號：" + c);
            }
        }
        return frac;
    }
}
