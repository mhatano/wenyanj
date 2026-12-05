package wenyanj.std;

import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;

/**
 * 泛型集合（java.util.LinkedHashSet 之漢字子類）。
 */
public class 集<甲> extends LinkedHashSet<甲> {
    public 集() {
        super();
    }

    public 集(Collection<? extends 甲> 源) {
        super(源);
    }

    @SafeVarargs
    public static <元> 集<元> 造(元... 諸元) {
        return new 集<>(Arrays.asList(諸元));
    }

    public boolean 加(甲 元) {
        return this.add(元);
    }

    public boolean 充(甲 元) {
        return this.add(元);
    }

    public boolean 除(甲 元) {
        return this.remove(元);
    }

    public boolean 含(甲 元) {
        return this.contains(元);
    }

    public int 長() {
        return this.size();
    }

    public boolean 空否() {
        return this.isEmpty();
    }

    public void 清() {
        this.clear();
    }

    public 集<甲> 交(集<甲> 他) {
        集<甲> 果 = new 集<>(this);
        果.retainAll(他);
        return 果;
    }

    public 集<甲> 併(集<甲> 他) {
        集<甲> 果 = new 集<>(this);
        果.addAll(他);
        return 果;
    }

    public 集<甲> 差(集<甲> 他) {
        集<甲> 果 = new 集<>(this);
        果.removeAll(他);
        return 果;
    }

    public 列<甲> 化列() {
        return new 列<>(this);
    }
}
