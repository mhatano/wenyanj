package wenyanj.std;

/**
 * 可變字串構造器（java.lang.StringBuilder 之漢字封裝）。
 */
public class 文構 {
    private final StringBuilder 內;

    public 文構() {
        this.內 = new StringBuilder();
    }

    public 文構(String 始) {
        this.內 = new StringBuilder(始);
    }

    public 文構 添(Object 值) {
        內.append(值);
        return this;
    }

    public 文構 添行(Object 值) {
        內.append(值).append(System.lineSeparator());
        return this;
    }

    public 文構 插(int 位, Object 值) {
        內.insert(位, 值);
        return this;
    }

    public 文構 刪(int 始, int 終) {
        內.delete(始, 終);
        return this;
    }

    public 文構 反() {
        內.reverse();
        return this;
    }

    public int 長() {
        return 內.length();
    }

    public String 成文() {
        return 內.toString();
    }

    @Override
    public String toString() {
        return 內.toString();
    }
}
