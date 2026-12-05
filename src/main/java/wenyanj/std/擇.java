package wenyanj.std;

import java.util.Objects;
import java.util.Optional;

/**
 * 可選值（java.util.Optional 之漢字封裝）。
 */
public final class 擇<甲> {
    private final Optional<甲> 內;

    private 擇(Optional<甲> 內) {
        this.內 = 內;
    }

    public static <元> 擇<元> 有(元 值) {
        return new 擇<>(Optional.of(值));
    }

    public static <元> 擇<元> 可空(元 值) {
        return new 擇<>(Optional.ofNullable(值));
    }

    public static <元> 擇<元> 無() {
        return new 擇<>(Optional.empty());
    }

    public boolean 存否() {
        return 內.isPresent();
    }

    public boolean 空否() {
        return 內.isEmpty();
    }

    public 甲 取() {
        return 內.orElseThrow();
    }

    public 甲 取或(甲 默) {
        return 內.orElse(默);
    }

    @Override
    public boolean equals(Object o) {
        return (o instanceof 擇<?> 他) && Objects.equals(內, 他.內);
    }

    @Override
    public int hashCode() {
        return 內.hashCode();
    }

    @Override
    public String toString() {
        return 內.isPresent() ? "擇[" + 內.get() + "]" : "擇[無]";
    }
}
