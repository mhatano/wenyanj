package wenyanj.std;

import java.util.function.Consumer;

/**
 * 消費函式契約（java.util.function.Consumer 之漢字橋接介面）。
 */
@FunctionalInterface
public interface 受<甲> extends Consumer<甲> {
    void 取(甲 元);

    @Override
    default void accept(甲 元) {
        取(元);
    }
}
