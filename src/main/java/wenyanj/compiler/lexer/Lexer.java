package wenyanj.compiler.lexer;

import wenyanj.compiler.CompileException;
import wenyanj.compiler.Diagnostic;
import wenyanj.compiler.SourcePos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 文言J 詞法分析器。
 */
public final class Lexer {
    private static final List<Map.Entry<String, TokenType>> KEYWORDS;

    static {
        Map<String, TokenType> kw = new LinkedHashMap<>();

        // Package & Import
        kw.put("卷曰", TokenType.KW_PACKAGE);
        kw.put("吾嘗觀", TokenType.KW_IMPORT_OPEN);
        kw.put("之書", TokenType.KW_IMPORT_CLOSE);
        kw.put("引", TokenType.KW_IMPORT);

        // Modifiers
        kw.put("公", TokenType.KW_PUBLIC);
        kw.put("私", TokenType.KW_PRIVATE);
        kw.put("護", TokenType.KW_PROTECTED);
        kw.put("靜", TokenType.KW_STATIC);
        kw.put("常", TokenType.KW_FINAL);
        kw.put("抽", TokenType.KW_ABSTRACT);
        kw.put("覆", TokenType.KW_OVERRIDE);

        // Type Declarations
        kw.put("列舉", TokenType.KW_ENUM);
        kw.put("具型參", TokenType.KW_TYPE_PARAMS);
        kw.put("類", TokenType.KW_CLASS);
        kw.put("契", TokenType.KW_INTERFACE);
        kw.put("承", TokenType.KW_EXTENDS);
        kw.put("超", TokenType.KW_SUPER_BOUND);
        kw.put("行", TokenType.KW_IMPLEMENTS);

        // Closers
        kw.put("是謂", TokenType.KW_END_PREFIX);
        kw.put("之列舉也", TokenType.KW_END_ENUM);
        kw.put("之類也", TokenType.KW_END_CLASS);
        kw.put("之契也", TokenType.KW_END_IFACE);
        kw.put("之造也", TokenType.KW_END_CTOR);
        kw.put("之術也", TokenType.KW_END_FUNC);

        // Functions & Constructors
        kw.put("吾有一術", TokenType.KW_FUNC_DECL);
        kw.put("欲行是術", TokenType.KW_WANT_RUN);
        kw.put("必先得", TokenType.KW_PARAMS);
        kw.put("必返", TokenType.KW_RETURNS);
        kw.put("無返", TokenType.KW_VOID_RET);
        kw.put("可拋", TokenType.KW_THROWS);
        kw.put("乃行是術曰", TokenType.KW_FUNC_BODY);
        kw.put("乃行是造曰", TokenType.KW_CTOR_BODY);
        kw.put("乃歸空", TokenType.KW_RETURN_VOID);
        kw.put("乃歸", TokenType.KW_RETURN_VOID);
        kw.put("乃得", TokenType.KW_RETURN);
        kw.put("匿術", TokenType.KW_LAMBDA);
        kw.put("術", TokenType.KW_FUNC);
        kw.put("造", TokenType.KW_CTOR);

        // Variables & Assignment
        kw.put("吾有", TokenType.KW_VAR_HAVE);
        kw.put("名之曰", TokenType.KW_NAMED);
        kw.put("昔之", TokenType.KW_PAST);
        kw.put("是矣", TokenType.KW_ASSIGN_END);
        kw.put("有", TokenType.KW_HAVE);
        kw.put("曰", TokenType.KW_SAY);
        kw.put("乃", TokenType.KW_IS_EXPR);
        kw.put("者", TokenType.KW_ZHE);
        kw.put("今", TokenType.KW_NOW);
        kw.put("其", TokenType.KW_IT);

        // Print
        kw.put("書之", TokenType.KW_PRINT_IT);
        kw.put("書", TokenType.KW_PRINT);

        // Operators & Expressions
        kw.put("所餘幾何", TokenType.KW_MOD_SUFFIX);
        kw.put("新造陣", TokenType.KW_NEW_ARRAY);
        kw.put("新造", TokenType.KW_NEW);
        kw.put("呼父造", TokenType.KW_SUPER_CTOR);
        kw.put("不大於", TokenType.KW_LE);
        kw.put("不小於", TokenType.KW_GE);
        kw.put("不等於", TokenType.KW_NEQ);
        kw.put("大於", TokenType.KW_GT);
        kw.put("小於", TokenType.KW_LT);
        kw.put("等於", TokenType.KW_EQ);
        kw.put("之位", TokenType.KW_INDEX);
        kw.put("之長", TokenType.KW_ARRAY_LEN);
        kw.put("加", TokenType.KW_ADD);
        kw.put("減", TokenType.KW_SUB);
        kw.put("乘", TokenType.KW_MUL);
        kw.put("除", TokenType.KW_DIV);
        kw.put("餘", TokenType.KW_MOD);
        kw.put("以", TokenType.KW_BY);
        kw.put("負", TokenType.KW_NEG);
        kw.put("非", TokenType.KW_NOT);
        kw.put("且", TokenType.KW_AND);
        kw.put("或若", TokenType.KW_ELIF);
        kw.put("或", TokenType.KW_OR);
        kw.put("屬", TokenType.KW_INSTANCEOF);
        kw.put("化", TokenType.KW_CAST);
        kw.put("為", TokenType.KW_AS);
        kw.put("施", TokenType.KW_APPLY);
        kw.put("呼", TokenType.KW_CALL);
        kw.put("於", TokenType.KW_ARG);
        kw.put("之", TokenType.KW_DOT);
        kw.put("己", TokenType.KW_THIS);
        kw.put("父", TokenType.KW_SUPER);

        // Control Flow
        kw.put("若餘者", TokenType.KW_DEFAULT);
        kw.put("若為", TokenType.KW_CASE);
        kw.put("若非", TokenType.KW_ELSE);
        kw.put("若", TokenType.KW_IF);
        kw.put("云云", TokenType.KW_END_BLOCK);
        kw.put("中之", TokenType.KW_IN);
        kw.put("凡", TokenType.KW_FOREACH);
        kw.put("為是", TokenType.KW_REPEAT);
        kw.put("遍", TokenType.KW_TIMES);
        kw.put("恆為是", TokenType.KW_LOOP_FOREVER);
        kw.put("之時", TokenType.KW_WHILE_END);
        kw.put("當", TokenType.KW_WHILE);
        kw.put("自", TokenType.KW_FOR_FROM);
        kw.put("至", TokenType.KW_FOR_TO);
        kw.put("之象", TokenType.KW_SWITCH_END);
        kw.put("察", TokenType.KW_SWITCH);
        kw.put("乃止", TokenType.KW_BREAK);
        kw.put("乃續", TokenType.KW_CONTINUE);

        // Exceptions
        kw.put("試", TokenType.KW_TRY);
        kw.put("捕", TokenType.KW_CATCH);
        kw.put("終", TokenType.KW_FINALLY);
        kw.put("拋", TokenType.KW_THROW);

        // Literals
        kw.put("陽", TokenType.BOOL_LIT);
        kw.put("陰", TokenType.BOOL_LIT);
        kw.put("無", TokenType.NULL_LIT);

        // Built-in Type Names (unquoted)
        String[] builtInTypes = {
                "非法引數異常", "非法狀態異常", "檔案未尋異常", "空指標異常",
                "越界異常", "算術異常", "運行異常", "入出異常", "數格異常", "可拋物", "異常",
                "陣工具", "亂數器", "執行緒", "可運行", "可比",
                "長整", "長數", "短整", "短數", "字節", "位元", "單浮", "小數",
                "標準", "文構", "寫像", "佇列", "算學", "檔案", "時刻", "正規",
                "整", "數", "浮", "實", "倍", "字", "爻", "言", "物", "虛", "空",
                "列", "集", "棧", "擇", "對", "陣", "文", "判", "映", "受"
        };
        for (String t : builtInTypes) {
            kw.put(t, TokenType.TYPE_NAME);
        }

        // Array length keyword in 新造陣【T】長 N (must come after 長整/長數)
        kw.put("長", TokenType.KW_LENGTH_KW);

        // Sort by descending key length for deterministic longest-match
        List<Map.Entry<String, TokenType>> sorted = new ArrayList<>(kw.entrySet());
        sorted.sort(Comparator.<Map.Entry<String, TokenType>>comparingInt(e -> e.getKey().length()).reversed());
        KEYWORDS = List.copyOf(sorted);
    }

    private final String fileName;
    private final String source;
    private int pos = 0;
    private int line = 1;
    private int col = 1;

    public Lexer(String fileName, String source) {
        this.fileName = fileName;
        this.source = source;
    }

    public List<Token> tokenize() {
        List<Token> tokens = new ArrayList<>();
        while (!isAtEnd()) {
            skipWhitespaceAndPunctuation();
            if (isAtEnd()) break;

            // Comments: 注曰 / 疏曰 / 批曰 followed by quoted text, or //
            if (trySkipComment()) {
                continue;
            }

            SourcePos startPos = currentPos();
            char c = peek();

            // String literal: 「「...」」
            if (startsWith("「「")) {
                tokens.add(readDoubleQuoteString(startPos));
                continue;
            }
            // String literal: 『...』
            if (c == '『') {
                tokens.add(readBookQuoteString(startPos));
                continue;
            }
            // Identifier: 「...」
            if (c == '「') {
                tokens.add(readIdentifier(startPos));
                continue;
            }
            // Char literal: ‘...’ or '...'
            if (c == '‘' || c == '\'') {
                tokens.add(readCharLiteral(startPos, c == '‘' ? '’' : '\''));
                continue;
            }
            // Delimiters
            if (c == '（' || c == '(') {
                advance();
                tokens.add(new Token(TokenType.LPAREN, String.valueOf(c), startPos));
                continue;
            }
            if (c == '）' || c == ')') {
                advance();
                tokens.add(new Token(TokenType.RPAREN, String.valueOf(c), startPos));
                continue;
            }
            if (c == '【') {
                advance();
                tokens.add(new Token(TokenType.LGEN, "【", startPos));
                continue;
            }
            if (c == '】') {
                advance();
                tokens.add(new Token(TokenType.RGEN, "】", startPos));
                continue;
            }
            if (c == '、' || c == ',') {
                advance();
                tokens.add(new Token(TokenType.COMMA, String.valueOf(c), startPos));
                continue;
            }
            if (c == '？' || c == '?') {
                advance();
                tokens.add(new Token(TokenType.KW_WILDCARD, String.valueOf(c), startPos));
                continue;
            }

            // ASCII number literal
            if (c >= '0' && c <= '9') {
                tokens.add(readAsciiNumber(startPos));
                continue;
            }

            // Chinese number literal
            if (ChineseNumberParser.isChineseNumStart(c)) {
                tokens.add(readChineseNumber(startPos));
                continue;
            }

            // Longest-match keyword / built-in type
            Token kwTok = tryMatchKeyword(startPos);
            if (kwTok != null) {
                tokens.add(kwTok);
                continue;
            }

            throw new CompileException(new Diagnostic(
                    Diagnostic.Severity.ERROR,
                    startPos,
                    "無法辨識之字元或語彙：「" + c + "」（若為自訂名稱，請以「...」括之）"
            ));
        }

        tokens.add(new Token(TokenType.EOF, "", currentPos()));
        return tokens;
    }

    private void skipWhitespaceAndPunctuation() {
        while (!isAtEnd()) {
            char c = peek();
            if (Character.isWhitespace(c) || c == '　' || c == '。' || c == '，' || c == '；' || c == '：') {
                advance();
            } else {
                break;
            }
        }
    }

    private boolean trySkipComment() {
        if (startsWith("//")) {
            while (!isAtEnd() && peek() != '\n') {
                advance();
            }
            return true;
        }
        if (startsWith("/*")) {
            advance();
            advance();
            while (!isAtEnd() && !startsWith("*/")) {
                advance();
            }
            if (!isAtEnd()) {
                advance();
                advance();
            }
            return true;
        }
        if (startsWith("注曰") || startsWith("疏曰") || startsWith("批曰")) {
            advance();
            advance();
            skipWhitespaceAndPunctuation();
            if (startsWith("「「")) {
                readDoubleQuoteString(currentPos());
            } else if (!isAtEnd() && peek() == '『') {
                readBookQuoteString(currentPos());
            } else if (!isAtEnd() && peek() == '「') {
                readIdentifier(currentPos());
            } else {
                // Skip until end of line
                while (!isAtEnd() && peek() != '\n') {
                    advance();
                }
            }
            return true;
        }
        return false;
    }

    private Token readDoubleQuoteString(SourcePos startPos) {
        advance(); // 「
        advance(); // 「
        StringBuilder sb = new StringBuilder();
        while (!isAtEnd() && !startsWith("」」")) {
            sb.append(readStringChar());
        }
        if (!startsWith("」」")) {
            throw new CompileException(new Diagnostic(Diagnostic.Severity.ERROR, startPos, "字串未閉合，缺少「」」」"));
        }
        advance(); // 」
        advance(); // 」
        String val = sb.toString();
        return new Token(TokenType.STRING, val, val, startPos);
    }

    private Token readBookQuoteString(SourcePos startPos) {
        advance(); // 『
        StringBuilder sb = new StringBuilder();
        while (!isAtEnd() && peek() != '』') {
            sb.append(readStringChar());
        }
        if (isAtEnd()) {
            throw new CompileException(new Diagnostic(Diagnostic.Severity.ERROR, startPos, "字串未閉合，缺少「』」"));
        }
        advance(); // 』
        String val = sb.toString();
        return new Token(TokenType.STRING, val, val, startPos);
    }

    private char readStringChar() {
        char c = advance();
        if (c == '\\' && !isAtEnd()) {
            char esc = advance();
            return switch (esc) {
                case 'n' -> '\n';
                case 't' -> '\t';
                case 'r' -> '\r';
                case '\\' -> '\\';
                case '"' -> '"';
                case '\'' -> '\'';
                case '「' -> '「';
                case '」' -> '」';
                default -> esc;
            };
        }
        return c;
    }

    private Token readIdentifier(SourcePos startPos) {
        advance(); // 「
        StringBuilder sb = new StringBuilder();
        while (!isAtEnd() && peek() != '」') {
            char c = advance();
            if (c == '\n' || c == '\r') {
                throw new CompileException(new Diagnostic(Diagnostic.Severity.ERROR, startPos, "名號不可跨行，缺少「」」"));
            }
            sb.append(c);
        }
        if (isAtEnd()) {
            throw new CompileException(new Diagnostic(Diagnostic.Severity.ERROR, startPos, "名號未閉合，缺少「」」"));
        }
        advance(); // 」
        String name = sb.toString().trim();
        if (name.isEmpty()) {
            throw new CompileException(new Diagnostic(Diagnostic.Severity.ERROR, startPos, "名號不可為空"));
        }
        return new Token(TokenType.IDENT, name, name, startPos);
    }

    private Token readCharLiteral(SourcePos startPos, char closing) {
        advance(); // opening quote
        if (isAtEnd() || peek() == closing) {
            throw new CompileException(new Diagnostic(Diagnostic.Severity.ERROR, startPos, "字元常數不可為空"));
        }
        char ch = readStringChar();
        if (isAtEnd() || peek() != closing) {
            throw new CompileException(new Diagnostic(Diagnostic.Severity.ERROR, startPos, "字元常數須僅含單一字元並以「" + closing + "」閉合"));
        }
        advance(); // closing quote
        return new Token(TokenType.CHAR, String.valueOf(ch), ch, startPos);
    }

    private Token readAsciiNumber(SourcePos startPos) {
        StringBuilder sb = new StringBuilder();
        boolean isDecimal = false;
        while (!isAtEnd() && peek() >= '0' && peek() <= '9') {
            sb.append(advance());
        }
        if (!isAtEnd() && peek() == '.' && pos + 1 < source.length()
                && source.charAt(pos + 1) >= '0' && source.charAt(pos + 1) <= '9') {
            isDecimal = true;
            sb.append(advance());
            while (!isAtEnd() && peek() >= '0' && peek() <= '9') {
                sb.append(advance());
            }
        }
        String raw = sb.toString();
        if (!isAtEnd() && (peek() == 'L' || peek() == 'l')) {
            if (isDecimal) {
                throw new CompileException(new Diagnostic(Diagnostic.Severity.ERROR, startPos, "小數不可附加長整後綴 L"));
            }
            advance();
            long v = Long.parseLong(raw);
            return new Token(TokenType.LONG_LIT, raw + "L", v, startPos);
        }
        if (!isAtEnd() && (peek() == 'f' || peek() == 'F')) {
            advance();
            float v = Float.parseFloat(raw);
            return new Token(TokenType.FLOAT_LIT, raw + "f", v, startPos);
        }
        if (isDecimal) {
            double v = Double.parseDouble(raw);
            return new Token(TokenType.DOUBLE_LIT, raw, v, startPos);
        }
        long lv = Long.parseLong(raw);
        if (lv > Integer.MAX_VALUE || lv < Integer.MIN_VALUE) {
            return new Token(TokenType.LONG_LIT, raw, lv, startPos);
        }
        return new Token(TokenType.INT_LIT, raw, (int) lv, startPos);
    }

    private Token readChineseNumber(SourcePos startPos) {
        StringBuilder intPart = new StringBuilder();
        while (!isAtEnd() && ChineseNumberParser.isChineseIntChar(peek())) {
            intPart.append(advance());
        }
        long intVal = ChineseNumberParser.parseInteger(intPart.toString());

        // Check decimal via 「點」
        if (!isAtEnd() && peek() == '點' && pos + 1 < source.length()
                && ChineseNumberParser.isDigitChar(source.charAt(pos + 1))) {
            advance(); // 點
            StringBuilder fracPart = new StringBuilder();
            while (!isAtEnd() && ChineseNumberParser.isDigitChar(peek())) {
                fracPart.append(advance());
            }
            double val = intVal + ChineseNumberParser.parseDotFraction(fracPart.toString());
            String text = intPart + "點" + fracPart;
            if (!isAtEnd() && peek() == '浮') {
                advance();
                return new Token(TokenType.FLOAT_LIT, text + "浮", (float) val, startPos);
            }
            return new Token(TokenType.DOUBLE_LIT, text, val, startPos);
        }

        // Check traditional Wenyan fraction via 「又...分釐毫絲忽微」
        if (!isAtEnd() && peek() == '又') {
            int savedPos = pos;
            int savedLine = line;
            int savedCol = col;
            advance(); // 又
            StringBuilder fracText = new StringBuilder();
            boolean sawFracUnit = false;
            while (!isAtEnd() && (ChineseNumberParser.isDigitChar(peek()) || ChineseNumberParser.isFracUnit(peek()))) {
                char fc = advance();
                if (ChineseNumberParser.isFracUnit(fc)) {
                    sawFracUnit = true;
                }
                fracText.append(fc);
            }
            if (sawFracUnit) {
                double val = intVal + ChineseNumberParser.parseTraditionalFraction(fracText.toString());
                String text = intPart + "又" + fracText;
                if (!isAtEnd() && peek() == '浮') {
                    advance();
                    return new Token(TokenType.FLOAT_LIT, text + "浮", (float) val, startPos);
                }
                return new Token(TokenType.DOUBLE_LIT, text, val, startPos);
            } else {
                // Rollback if 「又」 wasn't followed by fraction units
                pos = savedPos;
                line = savedLine;
                col = savedCol;
            }
        }

        // Optional explicit long suffix 'L' or 'l'
        if (!isAtEnd() && (peek() == 'L' || peek() == 'l')) {
            advance();
            return new Token(TokenType.LONG_LIT, intPart + "L", intVal, startPos);
        }

        if (intVal > Integer.MAX_VALUE || intVal < Integer.MIN_VALUE) {
            return new Token(TokenType.LONG_LIT, intPart.toString(), intVal, startPos);
        }
        return new Token(TokenType.INT_LIT, intPart.toString(), (int) intVal, startPos);
    }

    private Token tryMatchKeyword(SourcePos startPos) {
        for (Map.Entry<String, TokenType> entry : KEYWORDS) {
            String key = entry.getKey();
            if (startsWith(key)) {
                for (int i = 0; i < key.length(); i++) {
                    advance();
                }
                TokenType type = entry.getValue();
                if (type == TokenType.BOOL_LIT) {
                    return new Token(type, key, "陽".equals(key), startPos);
                }
                return new Token(type, key, startPos);
            }
        }
        return null;
    }

    private boolean startsWith(String prefix) {
        return source.startsWith(prefix, pos);
    }

    private boolean isAtEnd() {
        return pos >= source.length();
    }

    private char peek() {
        return source.charAt(pos);
    }

    private char advance() {
        char c = source.charAt(pos++);
        if (c == '\n') {
            line++;
            col = 1;
        } else {
            col++;
        }
        return c;
    }

    private SourcePos currentPos() {
        return new SourcePos(fileName, line, col);
    }
}
