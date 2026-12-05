package wenyanj.std;

/**
 * 可比較契約（java.lang.Comparable 之漢字橋接介面）。
 */
public interface 可比<甲> extends Comparable<甲> {
    int 比(甲 他);

    @Override
    default int compareTo(甲 他) {
        return 比(他);
    }
}
