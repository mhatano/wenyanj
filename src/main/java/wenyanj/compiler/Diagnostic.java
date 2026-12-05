package wenyanj.compiler;

/**
 * 編譯診斷訊息（錯誤或警告）。
 */
public record Diagnostic(Severity severity, SourcePos pos, String message) {
    public enum Severity {
        ERROR, WARNING
    }

    @Override
    public String toString() {
        String tag = severity == Severity.ERROR ? "錯誤" : "警告";
        return "[" + tag + "] " + pos + " - " + message;
    }
}
