package wenyanj.std;

/**
 * 算學函數與常數（java.lang.Math 之漢字介面）。
 */
public final class 算學 {
    public static final double 圓周率 = Math.PI;
    public static final double 自然數 = Math.E;

    private 算學() {}

    public static int 絕對(int 值) { return Math.abs(值); }
    public static long 絕對(long 值) { return Math.abs(值); }
    public static double 絕對(double 值) { return Math.abs(值); }

    public static int 大(int 甲, int 乙) { return Math.max(甲, 乙); }
    public static long 大(long 甲, long 乙) { return Math.max(甲, 乙); }
    public static double 大(double 甲, double 乙) { return Math.max(甲, 乙); }

    public static int 小(int 甲, int 乙) { return Math.min(甲, 乙); }
    public static long 小(long 甲, long 乙) { return Math.min(甲, 乙); }
    public static double 小(double 甲, double 乙) { return Math.min(甲, 乙); }

    public static double 冪(double 底, double 指) { return Math.pow(底, 指); }
    public static double 平方根(double 值) { return Math.sqrt(值); }
    public static double 立方根(double 值) { return Math.cbrt(值); }

    public static double 正弦(double 弧) { return Math.sin(弧); }
    public static double 餘弦(double 弧) { return Math.cos(弧); }
    public static double 正切(double 弧) { return Math.tan(弧); }
    public static double 反正弦(double 值) { return Math.asin(值); }
    public static double 反餘弦(double 值) { return Math.acos(值); }
    public static double 反正切(double 值) { return Math.atan(值); }

    public static double 對數(double 值) { return Math.log(值); }
    public static double 常用對數(double 值) { return Math.log10(值); }
    public static double 指數(double 值) { return Math.exp(值); }

    public static double 下取整(double 值) { return Math.floor(值); }
    public static double 上取整(double 值) { return Math.ceil(值); }
    public static long 四捨五入(double 值) { return Math.round(值); }

    public static double 亂數() { return Math.random(); }
    public static double 角化弧(double 度) { return Math.toRadians(度); }
    public static double 弧化角(double 弧) { return Math.toDegrees(弧); }
}
