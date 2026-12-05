package wenyanj.compiler.ast;

import wenyanj.compiler.SourcePos;

import java.util.List;

/**
 * 語句 AST 節點。
 */
public sealed interface Stmt permits
        Stmt.VarDeclStmt, Stmt.AssignStmt, Stmt.ExprStmt, Stmt.PrintStmt,
        Stmt.ReturnStmt, Stmt.IfStmt, Stmt.WhileStmt, Stmt.RepeatStmt,
        Stmt.ForRangeStmt, Stmt.ForEachStmt, Stmt.SwitchStmt,
        Stmt.BreakStmt, Stmt.ContinueStmt, Stmt.TryStmt, Stmt.ThrowStmt,
        Stmt.SuperCtorCallStmt {

    SourcePos pos();

    /**
     * 區域變數宣告。type 為 null 表示由初始表達式自動推論型別（如 `加「甲」以「乙」。名之曰「丙」。`）。
     */
    record VarDeclStmt(boolean isFinal, TypeRef type, String name, Expr initializer, SourcePos pos) implements Stmt {}

    record AssignStmt(Expr target, Expr value, SourcePos pos) implements Stmt {}
    record ExprStmt(Expr expr, SourcePos pos) implements Stmt {}

    /**
     * 輸出語句。expr 為 null 表示經典文言 `書之。`（輸出最近一次表達式或宣告變數）。
     */
    record PrintStmt(Expr expr, SourcePos pos) implements Stmt {}

    record ReturnStmt(Expr value, SourcePos pos) implements Stmt {}

    record IfBranch(Expr condition, List<Stmt> body, SourcePos pos) {}
    record IfStmt(List<IfBranch> branches, List<Stmt> elseBody, SourcePos pos) implements Stmt {}

    record WhileStmt(Expr condition, List<Stmt> body, SourcePos pos) implements Stmt {}
    record RepeatStmt(Expr count, List<Stmt> body, SourcePos pos) implements Stmt {}
    record ForRangeStmt(String varName, Expr start, Expr end, List<Stmt> body, SourcePos pos) implements Stmt {}
    record ForEachStmt(TypeRef elementType, String varName, Expr iterable, List<Stmt> body, SourcePos pos) implements Stmt {}

    record SwitchCase(Expr label, List<Stmt> body, SourcePos pos) {}
    record SwitchStmt(Expr selector, List<SwitchCase> cases, List<Stmt> defaultBody, SourcePos pos) implements Stmt {}

    record BreakStmt(SourcePos pos) implements Stmt {}
    record ContinueStmt(SourcePos pos) implements Stmt {}

    record CatchClause(TypeRef exceptionType, String varName, List<Stmt> body, SourcePos pos) {}
    record TryStmt(List<Stmt> tryBody, List<CatchClause> catches, List<Stmt> finallyBody, SourcePos pos) implements Stmt {}
    record ThrowStmt(Expr expr, SourcePos pos) implements Stmt {}

    record SuperCtorCallStmt(List<Expr> args, SourcePos pos) implements Stmt {}
}
