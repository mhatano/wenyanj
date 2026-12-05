package wenyanj.compiler.lexer;

import wenyanj.compiler.SourcePos;

/**
 * 詞法記號。
 */
public record Token(TokenType type, String text, Object literalValue, SourcePos pos) {
    public Token(TokenType type, String text, SourcePos pos) {
        this(type, text, null, pos);
    }

    @Override
    public String toString() {
        return type + "(" + text + ")@" + pos;
    }
}
