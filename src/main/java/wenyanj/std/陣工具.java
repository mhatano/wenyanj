package wenyanj.std;

import java.util.Arrays;

/**
 * 陣列工具（java.util.Arrays 之漢字介面）。
 */
public final class 陣工具 {
    private 陣工具() {}

    public static void 排(int[] 陣) { Arrays.sort(陣); }
    public static void 排(long[] 陣) { Arrays.sort(陣); }
    public static void 排(double[] 陣) { Arrays.sort(陣); }
    public static void 排(Object[] 陣) { Arrays.sort(陣); }

    public static int 二分尋(int[] 陣, int 鍵) { return Arrays.binarySearch(陣, 鍵); }
    public static int 二分尋(long[] 陣, long 鍵) { return Arrays.binarySearch(陣, 鍵); }
    public static int 二分尋(double[] 陣, double 鍵) { return Arrays.binarySearch(陣, 鍵); }
    public static int 二分尋(Object[] 陣, Object 鍵) { return Arrays.binarySearch(陣, 鍵); }

    public static String 成文(int[] 陣) { return Arrays.toString(陣); }
    public static String 成文(long[] 陣) { return Arrays.toString(陣); }
    public static String 成文(double[] 陣) { return Arrays.toString(陣); }
    public static String 成文(boolean[] 陣) { return Arrays.toString(陣); }
    public static String 成文(char[] 陣) { return Arrays.toString(陣); }
    public static String 成文(Object[] 陣) { return Arrays.toString(陣); }

    public static boolean 等(int[] 甲, int[] 乙) { return Arrays.equals(甲, 乙); }
    public static boolean 等(Object[] 甲, Object[] 乙) { return Arrays.equals(甲, 乙); }

    public static int[] 複(int[] 陣, int 新長) { return Arrays.copyOf(陣, 新長); }
    public static <甲> 甲[] 複(甲[] 陣, int 新長) { return Arrays.copyOf(陣, 新長); }
}
