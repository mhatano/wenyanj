package wenyanj.compiler.ast;

/**
 * 存取權與修飾詞。
 */
public enum Modifier {
    PUBLIC("public"),
    PRIVATE("private"),
    PROTECTED("protected"),
    STATIC("static"),
    FINAL("final"),
    ABSTRACT("abstract"),
    OVERRIDE("@Override");

    private final String javaKeyword;

    Modifier(String javaKeyword) {
        this.javaKeyword = javaKeyword;
    }

    public String javaKeyword() {
        return javaKeyword;
    }
}
