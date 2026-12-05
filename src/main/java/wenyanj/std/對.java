package wenyanj.std;

import java.util.Objects;

/**
 * 泛型二元組（Pair）。
 */
public final class 對<甲, 乙> {
    private final 甲 左值;
    private final 乙 右值;

    public 對(甲 左值, 乙 右值) {
        this.左值 = 左值;
        this.右值 = 右值;
    }

    public static <甲, 乙> 對<甲, 乙> 造(甲 左值, 乙 右值) {
        return new 對<>(左值, 右值);
    }

    public 甲 左() {
        return 左值;
    }

    public 乙 右() {
        return 右值;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof 對<?, ?> 他)) return false;
        return Objects.equals(左值, 他.左值) && Objects.equals(右值, 他.右值);
    }

    @Override
    public int hashCode() {
        return Objects.hash(左值, 右值);
    }

    @Override
    public String toString() {
        return "(" + 左值 + ", " + 右值 + ")";
    }
}
