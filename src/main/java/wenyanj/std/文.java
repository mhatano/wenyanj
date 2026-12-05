package wenyanj.std;

import java.util.Arrays;
import java.util.regex.Pattern;

/**
 * 字串工具（java.lang.String 之漢字介面）。
 */
public final class 文 {
    private 文() {}

    public static int 長(String 字串) {
        return 字串.length();
    }

    public static boolean 空否(String 字串) {
        return 字串.isEmpty();
    }

    public static String 截(String 字串, int 始) {
        return 字串.substring(始);
    }

    public static String 截(String 字串, int 始, int 終) {
        return 字串.substring(始, 終);
    }

    public static boolean 含(String 字串, String 子串) {
        return 字串.contains(子串);
    }

    public static boolean 始於(String 字串, String 首) {
        return 字串.startsWith(首);
    }

    public static boolean 終於(String 字串, String 尾) {
        return 字串.endsWith(尾);
    }

    public static int 尋(String 字串, String 子串) {
        return 字串.indexOf(子串);
    }

    public static String 替(String 字串, String 舊, String 新) {
        return 字串.replace(舊, 新);
    }

    public static 列<String> 分(String 字串, String 隔) {
        String[] 諸段 = 字串.split(Pattern.quote(隔), -1);
        return new 列<>(Arrays.asList(諸段));
    }

    public static String 去白(String 字串) {
        return 字串.strip();
    }

    public static String 大寫(String 字串) {
        return 字串.toUpperCase();
    }

    public static String 小寫(String 字串) {
        return 字串.toLowerCase();
    }

    public static String 併(String 隔, Iterable<?> 諸元) {
        StringBuilder sb = new StringBuilder();
        boolean 首 = true;
        for (Object 元 : 諸元) {
            if (!首) {
                sb.append(隔);
            }
            sb.append(元);
            首 = false;
        }
        return sb.toString();
    }

    public static char 字於(String 字串, int 位) {
        return 字串.charAt(位);
    }

    public static boolean 等(String 甲, String 乙) {
        return 甲 == null ? 乙 == null : 甲.equals(乙);
    }

    public static int 比(String 甲, String 乙) {
        return 甲.compareTo(乙);
    }

    public static String 格(String 式, Object... 諸參) {
        return String.format(式, 諸參);
    }

    public static int 化整(String 字串) {
        return Integer.parseInt(字串.strip());
    }

    public static long 化長(String 字串) {
        return Long.parseLong(字串.strip());
    }

    public static double 化實(String 字串) {
        return Double.parseDouble(字串.strip());
    }

    public static boolean 化爻(String 字串) {
        String s = 字串.strip();
        if ("陽".equals(s) || "true".equalsIgnoreCase(s)) return true;
        if ("陰".equals(s) || "false".equalsIgnoreCase(s)) return false;
        throw new IllegalArgumentException("無法化為爻：" + 字串);
    }

    public static String 化文(Object 值) {
        return String.valueOf(值);
    }
}
