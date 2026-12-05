package wenyanj.std;

/**
 * 執行緒（java.lang.Thread 之漢字封裝）。
 */
public class 執行緒 {
    private final Thread 內;

    public 執行緒(可運行 任務) {
        this.內 = new Thread(任務);
    }

    public 執行緒(String 名, 可運行 任務) {
        this.內 = new Thread(任務, 名);
    }

    public static 執行緒 造(可運行 任務) {
        return new 執行緒(任務);
    }

    public static void 眠(long 毫秒) throws InterruptedException {
        Thread.sleep(毫秒);
    }

    public void 啟() {
        內.start();
    }

    public void 待() throws InterruptedException {
        內.join();
    }

    public boolean 活否() {
        return 內.isAlive();
    }

    public String 名() {
        return 內.getName();
    }

    public void 設名(String 名) {
        內.setName(名);
    }
}
