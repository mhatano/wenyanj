package wenyanj.std;

import java.util.ArrayDeque;
import java.util.Iterator;

/**
 * 泛型堆疊／棧（後入先出，java.util.ArrayDeque 之漢字封裝）。
 */
public class 棧<甲> implements Iterable<甲> {
    private final ArrayDeque<甲> 內 = new ArrayDeque<>();

    public 棧<甲> 壓(甲 元) {
        內.push(元);
        return this;
    }

    public 甲 彈() {
        return 內.pop();
    }

    public 甲 窺() {
        return 內.peek();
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
