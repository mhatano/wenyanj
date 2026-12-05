package wenyanj.std;

/**
 * 可運行契約（java.lang.Runnable 之漢字橋接介面）。
 */
@FunctionalInterface
public interface 可運行 extends Runnable {
    void 行();

    @Override
    default void run() {
        行();
    }
}
