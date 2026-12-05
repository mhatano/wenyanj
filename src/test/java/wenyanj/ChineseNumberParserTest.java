package wenyanj;

import org.junit.jupiter.api.Test;
import wenyanj.compiler.lexer.ChineseNumberParser;

import static org.junit.jupiter.api.Assertions.*;

class ChineseNumberParserTest {
    @Test
    void parsesChineseIntegers() {
        assertEquals(0, ChineseNumberParser.parseInteger("零"));
        assertEquals(3, ChineseNumberParser.parseInteger("三"));
        assertEquals(10, ChineseNumberParser.parseInteger("十"));
        assertEquals(13, ChineseNumberParser.parseInteger("十三"));
        assertEquals(25, ChineseNumberParser.parseInteger("二十五"));
        assertEquals(108, ChineseNumberParser.parseInteger("一百零八"));
        assertEquals(2026, ChineseNumberParser.parseInteger("二千零二十六"));
        assertEquals(2026, ChineseNumberParser.parseInteger("二零二六"));
        assertEquals(35_000, ChineseNumberParser.parseInteger("三萬五千"));
        assertEquals(100_000_000L, ChineseNumberParser.parseInteger("一億"));
    }

    @Test
    void parsesChineseFractions() {
        assertEquals(0.14159, ChineseNumberParser.parseDotFraction("一四一五九"), 1e-9);
        assertEquals(0.1415, ChineseNumberParser.parseTraditionalFraction("一分四釐一毫五絲"), 1e-9);
    }
}
