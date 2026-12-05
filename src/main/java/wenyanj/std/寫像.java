package wenyanj.std;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 泛型鍵值寫像（java.util.LinkedHashMap 之漢字子類）。
 */
public class 寫像<鍵, 值> extends LinkedHashMap<鍵, 值> {
    public 寫像() {
        super();
    }

    public 寫像(Map<? extends 鍵, ? extends 值> 源) {
        super(源);
    }

    public 寫像<鍵, 值> 置(鍵 甲, 值 乙) {
        this.put(甲, 乙);
        return this;
    }

    public 值 取(鍵 甲) {
        return this.get(甲);
    }

    public 值 取或(鍵 甲, 值 默) {
        return this.getOrDefault(甲, 默);
    }

    public boolean 含鍵(鍵 甲) {
        return this.containsKey(甲);
    }

    public boolean 含值(值 乙) {
        return this.containsValue(乙);
    }

    public 值 除(鍵 甲) {
        return this.remove(甲);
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

    public 集<鍵> 諸鍵() {
        return new 集<>(this.keySet());
    }

    public 列<值> 諸值() {
        return new 列<>(this.values());
    }

    public 列<對<鍵, 值>> 諸項() {
        列<對<鍵, 值>> 果 = new 列<>(this.size());
        for (Map.Entry<鍵, 值> 項 : this.entrySet()) {
            果.add(new 對<>(項.getKey(), 項.getValue()));
        }
        return 果;
    }
}
