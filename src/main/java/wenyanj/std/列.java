package wenyanj.std;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * 泛型動態列（java.util.ArrayList 之漢字子類）。
 */
public class 列<甲> extends ArrayList<甲> {
    public 列() {
        super();
    }

    public 列(int 初容) {
        super(初容);
    }

    public 列(Collection<? extends 甲> 源) {
        super(源);
    }

    @SafeVarargs
    public static <元> 列<元> 造(元... 諸元) {
        return new 列<>(Arrays.asList(諸元));
    }

    public 列<甲> 充(甲 元) {
        this.add(元);
        return this;
    }

    public 列<甲> 加(甲 元) {
        this.add(元);
        return this;
    }

    public void 插(int 位, 甲 元) {
        this.add(位, 元);
    }

    public 甲 取(int 位) {
        return this.get(位);
    }

    public 甲 首() {
        return this.getFirst();
    }

    public 甲 尾() {
        return this.getLast();
    }

    public 甲 設(int 位, 甲 元) {
        return this.set(位, 元);
    }

    public 甲 除位(int 位) {
        return this.remove(位);
    }

    public boolean 除(甲 元) {
        return this.remove(元);
    }

    public int 長() {
        return this.size();
    }

    public boolean 空否() {
        return this.isEmpty();
    }

    public boolean 含(甲 元) {
        return this.contains(元);
    }

    public int 尋(甲 元) {
        return this.indexOf(元);
    }

    public void 清() {
        this.clear();
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public 列<甲> 排() {
        Collections.sort((ArrayList) this);
        return this;
    }

    public 列<甲> 排以(Comparator<? super 甲> 較器) {
        this.sort(較器);
        return this;
    }

    public 列<甲> 反() {
        Collections.reverse(this);
        return this;
    }

    public 列<甲> 截(int 始, int 終) {
        return new 列<>(this.subList(始, 終));
    }

    public 列<甲> 併(Collection<? extends 甲> 他) {
        this.addAll(他);
        return this;
    }

    public String 併文(String 隔) {
        return 文.併(隔, this);
    }

    public 列<甲> 濾(Predicate<甲> 判式) {
        列<甲> 果 = new 列<>();
        for (甲 元 : this) {
            if (判式.test(元)) {
                果.add(元);
            }
        }
        return 果;
    }

    public <乙> 列<乙> 映(Function<甲, 乙> 映式) {
        列<乙> 果 = new 列<>(this.size());
        for (甲 元 : this) {
            果.add(映式.apply(元));
        }
        return 果;
    }

    public 集<甲> 化集() {
        return new 集<>(this);
    }

    public 列<甲> 複() {
        return new 列<>(this);
    }
}
