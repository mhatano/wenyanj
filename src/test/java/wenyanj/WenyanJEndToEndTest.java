package wenyanj;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import wenyanj.compiler.WenyanJCompiler;
import wenyanj.compiler.codegen.JvmCompiler;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class WenyanJEndToEndTest {
    private final WenyanJCompiler compiler = new WenyanJCompiler();

    private String compileAndRun(String source, String mainName, Path tempDir) throws Exception {
        Path javaOut = tempDir.resolve("java");
        Path classOut = tempDir.resolve("classes");
        WenyanJCompiler.CompileResult res = compiler.compile(mainName + ".wyj", source, mainName, javaOut, classOut);

        // Verify intermediate .java files AND compiled .class JVM bytecode both exist!
        assertFalse(res.writtenJavaFiles().isEmpty(), "應輸出中間 Java 檔案");
        for (Path jf : res.writtenJavaFiles()) {
            assertTrue(Files.exists(jf), "中間 Java 檔案應存在：" + jf);
        }
        Path mainClassFile = classOut.resolve(res.mainClassName().replace('.', '/') + ".class");
        assertTrue(Files.exists(mainClassFile), "JVM .class 位元組碼應存在：" + mainClassFile);

        PrintStream origOut = System.out;
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        System.setOut(new PrintStream(baos, true, StandardCharsets.UTF_8));
        try {
            JvmCompiler.runMainClass(classOut, res.mainClassName(), new String[0]);
        } finally {
            System.setOut(origOut);
        }
        return baos.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    @Test
    void classicHelloWorldAndArithmetic(@TempDir Path tempDir) throws Exception {
        String code = """
                注曰。「「經典文言問好與四則運算」」
                吾有一言。曰「「問天地好在。」」。書之。
                吾有二數。曰三。曰五。名之曰「甲」。曰「乙」。
                加「甲」以「乙」。名之曰「和」。
                書「和」。
                乘「和」以二。昔之「甲」者。今其是矣。
                書「甲」。
                除十七以五。所餘幾何。書之。
                """;
        String out = compileAndRun(code, "問好測試", tempDir);
        assertEquals("問天地好在。\n8\n16\n2\n", out);
    }

    @Test
    void recursionLoopsAndControlFlow(@TempDir Path tempDir) throws Exception {
        String code = """
                吾有一術。名之曰「費氏」。
                欲行是術。必先得一整。曰「數」。必返整。
                乃行是術曰。
                  若「數」不大於一者。乃得「數」。云云。
                  施「費氏」於（減「數」以一）。名之曰「甲」。
                  施「費氏」於（減「數」以二）。名之曰「乙」。
                  加「甲」以「乙」。乃得其。
                是謂「費氏」之術也。

                吾有一整。曰零。名之曰「合」。
                為是五遍。
                  加「合」以二。昔之「合」者。今其是矣。
                云云。
                書「合」。

                書（施「費氏」於十）。
                """;
        String out = compileAndRun(code, "遞迴測試", tempDir);
        assertEquals("10\n55\n", out);
    }

    @Test
    void oopInheritanceAbstractAndInterfaces(@TempDir Path tempDir) throws Exception {
        String code = """
                公契「可鳴」。
                  術「鳴」。必返言。
                是謂「可鳴」之契也。

                抽公類「動物」行「可鳴」。
                  護常有一言。名之曰「名」。
                  公造。必先得言「名」。
                  乃行是造曰。
                    昔之己之「名」者。今「名」是矣。
                  是謂「動物」之造也。

                  公術「取名」。必返言。
                  乃行是術曰。
                    乃得己之「名」。
                  是謂「取名」之術也。
                是謂「動物」之類也。

                公類「犬」承「動物」。
                  公造。必先得言「名」。
                  乃行是造曰。
                    呼父造於「名」。
                  是謂「犬」之造也。

                  覆公術「鳴」。必返言。
                  乃行是術曰。
                    乃得加（呼己之「取名」）以「「：汪！」」。
                  是謂「鳴」之術也。
                是謂「犬」之類也。

                吾有一「動物」。乃新造「犬」於「「小白」」。名之曰「寵」。
                書（呼「寵」之「鳴」）。
                若「寵」屬「犬」者。
                  書「「確為犬類」」。
                云云。
                """;
        String out = compileAndRun(code, "繼承測試", tempDir);
        assertEquals("小白：汪！\n確為犬類\n", out);
    }

    @Test
    void genericsLambdasCollectionsAndEnumSwitch(@TempDir Path tempDir) throws Exception {
        String code = Files.readString(Path.of("examples/泛型與高階術.wyj"), StandardCharsets.UTF_8);
        String out = compileAndRun(code, "泛型範例測試", tempDir);
        String expected = """
                偶數平方：4, 16, 36
                甲：95
                乙：88
                較晚之日：2026-12-05
                冬日雪寒
                """;
        assertEquals(expected, out);
    }

    @Test
    void shapesExampleWithComparableAndExceptions(@TempDir Path tempDir) throws Exception {
        String code = Files.readString(Path.of("examples/形狀與契約.wyj"), StandardCharsets.UTF_8);
        String out = compileAndRun(code, "形狀範例測試", tempDir);
        assertTrue(out.contains("圓(半徑=2.0) 面積=12.57"));
        assertTrue(out.contains("圓(半徑=3.5) 面積=38.48"));
        assertTrue(out.contains("圓(半徑=5.0) 面積=78.54"));
        assertTrue(out.contains("捕獲預期異常：半徑不可為負"));
    }

    @Test
    void arraysCastingAndKanjiStdlibApis(@TempDir Path tempDir) throws Exception {
        Path testFile = tempDir.resolve("測試檔.txt");
        String escapedPath = testFile.toAbsolutePath().toString().replace("\\", "\\\\");
        String code = """
                吾有一陣【整】。乃新造陣【整】曰五、二、九、一。名之曰「陣」。
                呼陣工具之「排」於「陣」。
                書「陣」之長。
                書「陣」之位零。
                書「陣」之位三。

                吾有一實。曰三又一分四釐一毫五絲。名之曰「率」。
                吾有一整。乃化「率」為整。名之曰「整率」。
                書「整率」。

                吾有一棧【言】。名之曰「棧」。
                呼「棧」之「壓」於「「底」」。
                呼「棧」之「壓」於「「頂」」。
                書（呼「棧」之「彈」）。

                吾有一佇列【整】。名之曰「隊」。
                呼「隊」之「入」於十。
                呼「隊」之「入」於二十。
                書（呼「隊」之「出」）。

                吾有一擇【言】。乃呼擇之「有」於「「明月」」。名之曰「月」。
                書（呼「月」之「取」）。

                吾有一言。曰「「  hello world  」」。名之曰「句」。
                書（呼（呼「句」之「去白」）之「大寫」）。
                書（呼正規之「配否」於「「[0-9]+」」於「「2026」」）。

                呼檔案之「寫文」於「「%s」」於「「文言爪哇」」。
                書（呼檔案之「讀文」於「「%s」」）。

                試。
                  吾有一整。乃除十以零。名之曰「商」。
                  書「商」。
                捕算術異常曰「誤」。
                  書「「捕獲除零」」。
                終。
                  書「「終必執行」」。
                云云。
                """.formatted(escapedPath, escapedPath);

        String out = compileAndRun(code, "標準庫測試", tempDir);
        String expected = """
                4
                1
                9
                3
                頂
                10
                明月
                HELLO WORLD
                true
                文言爪哇
                捕獲除零
                終必執行
                """;
        assertEquals(expected, out);
    }

    @Test
    void helloExampleFileRuns(@TempDir Path tempDir) throws Exception {
        String code = Files.readString(Path.of("examples/問天地.wyj"), StandardCharsets.UTF_8);
        String out = compileAndRun(code, "問天地測試", tempDir);
        assertEquals("問天地好在。\n", out);
    }

    @Test
    void fibonacciExampleFileRuns(@TempDir Path tempDir) throws Exception {
        String code = Files.readString(Path.of("examples/費氏數列.wyj"), StandardCharsets.UTF_8);
        String out = compileAndRun(code, "費氏數列測試", tempDir);
        assertEquals("費氏數列前十項：0, 1, 1, 2, 3, 5, 8, 13, 21, 34\n", out);
    }
}
