package wenyanj.std;

import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 正規表達式（java.util.regex.Pattern / Matcher 之漢字介面）。
 */
public final class 正規 {
    private 正規() {}

    public static boolean 配否(String 式, String 字串) {
        return Pattern.matches(式, 字串);
    }

    public static boolean 含否(String 式, String 字串) {
        return Pattern.compile(式).matcher(字串).find();
    }

    public static 列<String> 尋全(String 式, String 字串) {
        列<String> 果 = new 列<>();
        Matcher m = Pattern.compile(式).matcher(字串);
        while (m.find()) {
            果.add(m.group());
        }
        return 果;
    }

    public static String 替全(String 式, String 字串, String 換) {
        return Pattern.compile(式).matcher(字串).replaceAll(換);
    }

    public static 列<String> 分(String 式, String 字串) {
        return new 列<>(Arrays.asList(Pattern.compile(式).split(字串, -1)));
    }
}
