package wenyanj.std;

import java.util.ArrayDeque;
import java.util.Iterator;

/**
 * 泛型佇列（先入先出，java.util.ArrayDeque 之漢字封裝）。
 */
public class 佇列<甲> implements Iterable<甲> {
    private final ArrayDeque<甲> 內 = new ArrayDeque<>();

    public 佇列<甲> 入(甲 元) {
        內.addLast(元);
        return this;
    }

    public 甲 出() {
        return 內.pollFirst();
    }

    public 甲 窺() {
        return 內.peekFirst();
    }

    public int 長() {
        return 內.size();
    }

    public boolean 空否() {
        return 內.isEmpty();
    }

    public void 清() {
        內.clear();
    }

    @Override
    public Iterator<甲> iterator() {
        return 內.iterator();
    }

    @Override
    public String toString() {
        return 內.toString();
    }
}
