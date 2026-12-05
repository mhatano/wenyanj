package wenyanj.compiler.types;

import wenyanj.compiler.ast.Decl;
import wenyanj.compiler.ast.Expr;
import wenyanj.compiler.ast.Stmt;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 通過靜態型別檢查後的語意分析結果（供爪哇程式碼生成器使用）。
 */
public final class CheckedProgram {
    private final Decl.CompilationUnit unit;
    private final TypeRegistry registry;
    private final Map<Expr, WType> exprTypes = new IdentityHashMap<>();
    private final Map<Expr.CallExpr, String> resolvedJavaMethodNames = new IdentityHashMap<>();
    private final Map<Stmt.VarDeclStmt, WType> resolvedVarTypes = new IdentityHashMap<>();
    private final Map<Stmt.ForEachStmt, WType> resolvedForEachTypes = new IdentityHashMap<>();
    private final Map<Stmt.ExprStmt, String> implicitItTempNames = new IdentityHashMap<>();
    private final Map<Expr.ItExpr, String> itBindings = new IdentityHashMap<>();
    private final Map<Stmt.PrintStmt, String> printItTargets = new IdentityHashMap<>();
    private final Map<Expr.VarRef, String> staticTypeRefs = new IdentityHashMap<>();
    private final Set<String> usedImplicitTemps = new HashSet<>();

    public CheckedProgram(Decl.CompilationUnit unit, TypeRegistry registry) {
        this.unit = unit;
        this.registry = registry;
    }

    public Decl.CompilationUnit unit() { return unit; }
    public TypeRegistry registry() { return registry; }

    public void setExprType(Expr expr, WType type) { exprTypes.put(expr, type); }
    public WType getExprType(Expr expr) { return exprTypes.get(expr); }

    public void setResolvedJavaMethodName(Expr.CallExpr call, String javaName) {
        resolvedJavaMethodNames.put(call, javaName);
    }
    public String getResolvedJavaMethodName(Expr.CallExpr call) {
        return resolvedJavaMethodNames.getOrDefault(call, call.methodName());
    }

    public void setResolvedVarType(Stmt.VarDeclStmt decl, WType type) { resolvedVarTypes.put(decl, type); }
    public WType getResolvedVarType(Stmt.VarDeclStmt decl) { return resolvedVarTypes.get(decl); }

    public void setResolvedForEachType(Stmt.ForEachStmt stmt, WType type) { resolvedForEachTypes.put(stmt, type); }
    public WType getResolvedForEachType(Stmt.ForEachStmt stmt) { return resolvedForEachTypes.get(stmt); }

    public void setImplicitItTemp(Stmt.ExprStmt stmt, String tempName) { implicitItTempNames.put(stmt, tempName); }
    public String getImplicitItTemp(Stmt.ExprStmt stmt) { return implicitItTempNames.get(stmt); }

    public void setItBinding(Expr.ItExpr it, String tempName) {
        itBindings.put(it, tempName);
        usedImplicitTemps.add(tempName);
    }
    public String getItBinding(Expr.ItExpr it) { return itBindings.get(it); }

    public void setPrintItTarget(Stmt.PrintStmt stmt, String targetVar) {
        printItTargets.put(stmt, targetVar);
        usedImplicitTemps.add(targetVar);
    }
    public String getPrintItTarget(Stmt.PrintStmt stmt) { return printItTargets.get(stmt); }

    public boolean isImplicitTempUsed(String tempName) { return usedImplicitTemps.contains(tempName); }

    public void setStaticTypeRef(Expr.VarRef vr, String javaTypeName) { staticTypeRefs.put(vr, javaTypeName); }
    public String getStaticTypeRef(Expr.VarRef vr) { return staticTypeRefs.get(vr); }
}
