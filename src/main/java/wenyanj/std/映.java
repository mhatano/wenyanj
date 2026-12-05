package wenyanj.std;

import java.util.function.Function;

/**
 * 映射函式契約（java.util.function.Function 之漢字橋接介面）。
 */
@FunctionalInterface
public interface 映<甲, 乙> extends Function<甲, 乙> {
    乙 施(甲 元);

    @Override
    default 乙 apply(甲 元) {
        return 施(元);
    }
}
