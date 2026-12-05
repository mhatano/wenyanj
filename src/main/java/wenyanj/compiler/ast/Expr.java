package wenyanj.compiler.ast;

import wenyanj.compiler.SourcePos;

import java.util.List;

/**
 * 表達式 AST 節點。
 */
public sealed interface Expr permits
        Expr.IntLit, Expr.LongLit, Expr.DoubleLit, Expr.FloatLit,
        Expr.BoolLit, Expr.CharLit, Expr.StringLit, Expr.NullLit,
        Expr.ThisExpr, Expr.SuperExpr, Expr.ItExpr, Expr.VarRef,
        Expr.MemberAccess, Expr.ArrayIndex, Expr.ArrayLength,
        Expr.UnaryExpr, Expr.BinaryExpr, Expr.InstanceOfExpr, Expr.CastExpr,
        Expr.CallExpr, Expr.NewExpr, Expr.NewArrayExpr, Expr.LambdaExpr {

    SourcePos pos();

    enum UnaryOp {
        NEG("-"), NOT("!");
        private final String javaOp;
        UnaryOp(String javaOp) { this.javaOp = javaOp; }
        public String javaOp() { return javaOp; }
    }

    enum BinaryOp {
        ADD("+"), SUB("-"), MUL("*"), DIV("/"), MOD("%"),
        LT("<"), GT(">"), LE("<="), GE(">="), EQ("=="), NEQ("!="),
        AND("&&"), OR("||");
        private final String javaOp;
        BinaryOp(String javaOp) { this.javaOp = javaOp; }
        public String javaOp() { return javaOp; }
    }

    record IntLit(int value, SourcePos pos) implements Expr {}
    record LongLit(long value, SourcePos pos) implements Expr {}
    record DoubleLit(double value, SourcePos pos) implements Expr {}
    record FloatLit(float value, SourcePos pos) implements Expr {}
    record BoolLit(boolean value, SourcePos pos) implements Expr {}
    record CharLit(char value, SourcePos pos) implements Expr {}
    record StringLit(String value, SourcePos pos) implements Expr {}
    record NullLit(SourcePos pos) implements Expr {}

    record ThisExpr(SourcePos pos) implements Expr {}
    record SuperExpr(SourcePos pos) implements Expr {}
    record ItExpr(SourcePos pos) implements Expr {}
    record VarRef(String name, SourcePos pos) implements Expr {}

    record MemberAccess(Expr target, String memberName, SourcePos pos) implements Expr {}
    record ArrayIndex(Expr array, Expr index, SourcePos pos) implements Expr {}
    record ArrayLength(Expr array, SourcePos pos) implements Expr {}

    record UnaryExpr(UnaryOp op, Expr operand, SourcePos pos) implements Expr {}
    record BinaryExpr(BinaryOp op, Expr left, Expr right, SourcePos pos) implements Expr {}
    record InstanceOfExpr(Expr expr, TypeRef type, SourcePos pos) implements Expr {}
    record CastExpr(Expr expr, TypeRef targetType, SourcePos pos) implements Expr {}

    record CallExpr(Expr receiver, String methodName, List<Expr> args, SourcePos pos) implements Expr {}
    record NewExpr(TypeRef type, List<Expr> args, SourcePos pos) implements Expr {}
    record NewArrayExpr(TypeRef elementType, Expr length, List<Expr> elements, SourcePos pos) implements Expr {}
    record LambdaExpr(List<String> paramNames, Expr bodyExpr, List<Stmt> bodyStmts, SourcePos pos) implements Expr {}
}
