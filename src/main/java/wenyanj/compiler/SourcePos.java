package wenyanj.compiler;

/**
 * 源碼位置（檔名、行號、列號，皆自一開始）。
 */
public record SourcePos(String fileName, int line, int column) {
    public static final SourcePos SYNTHETIC = new SourcePos("<synthetic>", 0, 0);

    @Override
    public String toString() {
        return fileName + ":" + line + ":" + column;
    }
}
