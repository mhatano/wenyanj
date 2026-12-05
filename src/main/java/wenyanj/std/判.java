package wenyanj.std;

import java.util.function.Predicate;

/**
 * 判定函式契約（java.util.function.Predicate 之漢字橋接介面）。
 */
@FunctionalInterface
public interface 判<甲> extends Predicate<甲> {
    boolean 驗(甲 元);

    @Override
    default boolean test(甲 元) {
        return 驗(元);
    }
}
