package wenyanj.std;

import java.util.Random;

/**
 * 偽亂數生成器（java.util.Random 之漢字封裝）。
 */
public class 亂數器 {
    private final Random 內;

    public 亂數器() {
        this.內 = new Random();
    }

    public 亂數器(long 種) {
        this.內 = new Random(種);
    }

    public int 次整() {
        return 內.nextInt();
    }

    public int 次整(int 界) {
        return 內.nextInt(界);
    }

    public int 次整(int 始, int 終) {
        return 內.nextInt(始, 終);
    }

    public long 次長() {
        return 內.nextLong();
    }

    public double 次實() {
        return 內.nextDouble();
    }

    public boolean 次爻() {
        return 內.nextBoolean();
    }
}
