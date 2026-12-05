package wenyanj.std;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 * 日期與時刻（java.time.LocalDateTime 之漢字封裝）。
 */
public final class 時刻 implements 可比<時刻> {
    private final LocalDateTime 內;

    private 時刻(LocalDateTime 內) {
        this.內 = 內;
    }

    public static 時刻 今() {
        return new 時刻(LocalDateTime.now());
    }

    public static 時刻 造(int 年, int 月, int 日, int 時, int 分, int 秒) {
        return new 時刻(LocalDateTime.of(年, 月, 日, 時, 分, 秒));
    }

    public static 時刻 造日(int 年, int 月, int 日) {
        return new 時刻(LocalDateTime.of(年, 月, 日, 0, 0, 0));
    }

    public int 年() { return 內.getYear(); }
    public int 月() { return 內.getMonthValue(); }
    public int 日() { return 內.getDayOfMonth(); }
    public int 時() { return 內.getHour(); }
    public int 分() { return 內.getMinute(); }
    public int 秒() { return 內.getSecond(); }

    public 時刻 加日(long 日數) { return new 時刻(內.plusDays(日數)); }
    public 時刻 加時(long 時數) { return new 時刻(內.plusHours(時數)); }
    public 時刻 加分(long 分數) { return new 時刻(內.plusMinutes(分數)); }
    public 時刻 加秒(long 秒數) { return new 時刻(內.plusSeconds(秒數)); }

    public boolean 早於(時刻 他) { return 內.isBefore(他.內); }
    public boolean 晚於(時刻 他) { return 內.isAfter(他.內); }

    public String 格(String 式) {
        return 內.format(DateTimeFormatter.ofPattern(式));
    }

    public String 成文() {
        return 內.toString();
    }

    @Override
    public int 比(時刻 他) {
        return 內.compareTo(他.內);
    }

    @Override
    public boolean equals(Object o) {
        return (o instanceof 時刻 他) && Objects.equals(內, 他.內);
    }

    @Override
    public int hashCode() {
        return 內.hashCode();
    }

    @Override
    public String toString() {
        return 內.toString();
    }
}
