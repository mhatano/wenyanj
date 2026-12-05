package wenyanj.std;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * 標準入出與系統（java.lang.System 之漢字介面）。
 */
public final class 標準 {
    private static BufferedReader 讀入器;

    private 標準() {}

    public static void 書(Object 值) {
        System.out.println(值);
    }

    public static void 書() {
        System.out.println();
    }

    public static void 印(Object 值) {
        System.out.print(值);
    }

    public static void 書誤(Object 值) {
        System.err.println(值);
    }

    public static String 讀行() throws IOException {
        if (讀入器 == null) {
            讀入器 = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        }
        return 讀入器.readLine();
    }

    public static long 現時() {
        return System.currentTimeMillis();
    }

    public static long 奈秒() {
        return System.nanoTime();
    }

    public static String 環境(String 名) {
        return System.getenv(名);
    }

    public static void 退(int 碼) {
        System.exit(碼);
    }
}
