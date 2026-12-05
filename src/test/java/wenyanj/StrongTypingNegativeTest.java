package wenyanj;

import org.junit.jupiter.api.Test;
import wenyanj.compiler.CompileException;
import wenyanj.compiler.WenyanJCompiler;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 驗證文言J 在靜態型別檢查階段即嚴格攔截各類 Java 等級型別錯誤（不依賴執行期或 javac 才發現）。
 */
class StrongTypingNegativeTest {
    private final WenyanJCompiler compiler = new WenyanJCompiler();

    private void assertTypeError(String code, String expectedFragment) {
        CompileException ex = assertThrows(CompileException.class, () -> compiler.check("錯誤測試.wyj", code));
        assertTrue(ex.getMessage().contains(expectedFragment),
                "預期錯誤訊息包含「" + expectedFragment + "」，實際訊息：\n" + ex.getMessage());
    }

    @Test
    void rejectsStringAssignedToInt() {
        assertTypeError("""
                吾有一整。曰「「非數」」。名之曰「甲」。
                """, "型別不符");
    }

    @Test
    void rejectsImplicitNarrowingDoubleToInt() {
        assertTypeError("""
                吾有一實。曰三點一四。名之曰「實數」。
                吾有一整。乃「實數」。名之曰「整數」。
                """, "型別不符");
    }

    @Test
    void rejectsNullAssignedToPrimitive() {
        assertTypeError("""
                吾有一整。曰無。名之曰「甲」。
                """, "型別不符");
    }

    @Test
    void rejectsWrongGenericElementInsertedIntoList() {
        assertTypeError("""
                吾有一列【言】。名之曰「表」。
                呼「表」之「充」於一百。
                """, "引數不符");
    }

    @Test
    void enforcesJavaGenericInvariance() {
        assertTypeError("""
                吾有一列【言】。名之曰「言表」。
                吾有一列【物】。乃「言表」。名之曰「物表」。
                """, "型別不符");
    }

    @Test
    void rejectsReassigningFinalVariable() {
        assertTypeError("""
                吾有一常整。曰十。名之曰「限」。
                昔之「限」者。今二十是矣。
                """, "常數（final）");
    }

    @Test
    void rejectsNonBooleanConditionInIf() {
        assertTypeError("""
                吾有一整。曰一。名之曰「甲」。
                若「甲」者。
                  書「甲」。
                云云。
                """, "爻(boolean)");
    }

    @Test
    void rejectsMissingReturnPath() {
        assertTypeError("""
                吾有一術。名之曰「求值」。
                必先得整「甲」。必返整。
                乃行是術曰。
                  若「甲」大於零者。
                    乃得「甲」。
                  云云。
                是謂「求值」之術也。
                """, "並非所有路徑皆有「乃得」返值");
    }

    @Test
    void rejectsUnimplementedInterfaceMethod() {
        assertTypeError("""
                公契「可鳴」。
                  術「鳴」。必返言。
                是謂「可鳴」之契也。

                公類「默」行「可鳴」。
                是謂「默」之類也。
                """, "未實作抽象術「鳴」");
    }

    @Test
    void rejectsInvalidOverrideAnnotation() {
        assertTypeError("""
                公類「甲」。
                  覆公術「無此法」。無返。
                  乃行是術曰。
                  是謂「無此法」之術也。
                是謂「甲」之類也。
                """, "標註「覆」(@Override)");
    }

    @Test
    void rejectsInstantiatingAbstractClassOrInterface() {
        assertTypeError("""
                公契「契一」。
                  術「行」。無返。
                是謂「契一」之契也。

                吾有一「契一」。乃新造「契一」。名之曰「物」。
                """, "不可直接「新造」");
    }

    @Test
    void rejectsBreakOutsideLoop() {
        assertTypeError("""
                乃止。
                """, "僅可用於迴圈");
    }
}
