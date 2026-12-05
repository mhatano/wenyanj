package wenyanj.compiler.types;

import wenyanj.compiler.CompileException;
import wenyanj.compiler.Diagnostic;
import wenyanj.compiler.SourcePos;
import wenyanj.compiler.ast.Decl;
import wenyanj.compiler.ast.Expr;
import wenyanj.compiler.ast.Modifier;
import wenyanj.compiler.ast.Stmt;
import wenyanj.compiler.ast.TypeRef;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 文言J 靜態型別檢查器：在轉譯至 Java 之前先以 Java 等級嚴格型別系統驗證程式正確性。
 */
public final class TypeChecker {
    private record VarSymbol(String name, WType type, boolean isFinal, boolean isField) {}

    private static final class Scope {
        final Scope parent;
        final Map<String, VarSymbol> vars = new LinkedHashMap<>();
        String lastItName;
        WType lastItType;
        String lastDeclaredVar;

        Scope(Scope parent) {
            this.parent = parent;
        }

        void define(VarSymbol v) {
            vars.put(v.name(), v);
            lastDeclaredVar = v.name();
        }

        VarSymbol lookup(String name) {
            VarSymbol v = vars.get(name);
            if (v != null) return v;
            return parent != null ? parent.lookup(name) : null;
        }

        boolean isDefinedLocally(String name) {
            return vars.containsKey(name);
        }
    }

    private final Decl.CompilationUnit unit;
    private final TypeRegistry registry;
    private final CheckedProgram checked;
    private final List<Diagnostic> diagnostics = new ArrayList<>();
    private final Map<String, List<TypeRegistry.MethodSymbol>> topLevelFunctions = new LinkedHashMap<>();

    // Current checking context
    private TypeRegistry.TypeSymbol currentClass;
    private Map<String, WType.TypeVarType> currentTypeVars = new HashMap<>();
    private WType currentReturnType = WType.VoidType.INSTANCE;
    private boolean inStaticContext = true;
    private boolean inConstructor = false;
    private int loopDepth = 0;
    private int switchDepth = 0;
    private int tempCounter = 0;

    public TypeChecker(Decl.CompilationUnit unit) {
        this.unit = unit;
        this.registry = new TypeRegistry(unit.packageName());
        this.checked = new CheckedProgram(unit, registry);
    }

    public CheckedProgram check() {
        // Register imports
        for (Decl.ImportDecl imp : unit.imports()) {
            registry.registerImport(imp.target());
        }

        // Pass 1a: Register all user type shells (classes, interfaces, enums)
        for (Decl.TypeDecl td : unit.typeDecls()) {
            registerTypeShell(td);
        }

        // Pass 1b: Populate members, inheritance, and top-level functions
        for (Decl.TypeDecl td : unit.typeDecls()) {
            populateTypeMembers(td);
        }
        for (Decl.MethodDecl fn : unit.topLevelFunctions()) {
            TypeRegistry.MethodSymbol ms = buildMethodSymbol(fn, Map.of(), true);
            topLevelFunctions.computeIfAbsent(fn.name(), k -> new ArrayList<>()).add(ms);
        }

        // Pass 1c: Validate inheritance cycles & abstract method contracts
        for (Decl.TypeDecl td : unit.typeDecls()) {
            validateTypeHierarchy(td);
        }

        // Pass 2: Check all bodies
        for (Decl.TypeDecl td : unit.typeDecls()) {
            checkTypeBody(td);
        }
        for (Decl.MethodDecl fn : unit.topLevelFunctions()) {
            checkTopLevelFunction(fn);
        }
        if (!unit.topLevelStmts().isEmpty()) {
            currentClass = null;
            currentTypeVars = new HashMap<>();
            currentReturnType = WType.VoidType.INSTANCE;
            inStaticContext = true;
            inConstructor = false;
            Scope mainScope = new Scope(null);
            // Provide standard args parameter
            mainScope.define(new VarSymbol("命令參數", new WType.ArrayType(WType.ClassType.STRING), true, false));
            checkStmtList(unit.topLevelStmts(), mainScope);
        }

        if (!diagnostics.isEmpty()) {
            throw new CompileException(diagnostics);
        }
        return checked;
    }

    // ==================== Pass 1: Declarations ====================

    private String qualifyUserName(String simpleName) {
        return unit.packageName() == null ? simpleName : unit.packageName() + "." + simpleName;
    }

    private void registerTypeShell(Decl.TypeDecl td) {
        String qname = qualifyUserName(td.name());
        if (registry.getTypeSymbol(qname) != null) {
            error(td.pos(), "重複宣告型別「" + td.name() + "」");
            return;
        }
        switch (td) {
            case Decl.ClassDecl cd -> {
                TypeRegistry.TypeKind kind = cd.modifiers().contains(Modifier.ABSTRACT)
                        ? TypeRegistry.TypeKind.ABSTRACT_CLASS
                        : TypeRegistry.TypeKind.CLASS;
                List<String> tps = cd.typeParams().stream().map(Decl.TypeParamDecl::name).toList();
                registry.registerUserType(new TypeRegistry.TypeSymbol(qname, kind, tps));
            }
            case Decl.InterfaceDecl id -> {
                List<String> tps = id.typeParams().stream().map(Decl.TypeParamDecl::name).toList();
                registry.registerUserType(new TypeRegistry.TypeSymbol(qname, TypeRegistry.TypeKind.INTERFACE, tps));
            }
            case Decl.EnumDecl ed -> {
                registry.registerUserType(new TypeRegistry.TypeSymbol(qname, TypeRegistry.TypeKind.ENUM, List.of()));
            }
        }
    }

    private Map<String, WType.TypeVarType> buildTypeVarMap(List<Decl.TypeParamDecl> decls, Map<String, WType.TypeVarType> outer) {
        Map<String, WType.TypeVarType> map = new HashMap<>(outer);
        // First pass: register names so recursive bounds like <T extends Comparable<T>> resolve!
        for (Decl.TypeParamDecl tp : decls) {
            map.put(tp.name(), new WType.TypeVarType(tp.name(), List.of()));
        }
        // Second pass: resolve bounds
        for (Decl.TypeParamDecl tp : decls) {
            List<WType> bounds = new ArrayList<>();
            for (TypeRef b : tp.bounds()) {
                bounds.add(resolveCheckedType(b, map));
            }
            map.put(tp.name(), new WType.TypeVarType(tp.name(), bounds));
        }
        return map;
    }

    private void populateTypeMembers(Decl.TypeDecl td) {
        String qname = qualifyUserName(td.name());
        TypeRegistry.TypeSymbol sym = registry.getTypeSymbol(qname);
        if (sym == null) return;

        switch (td) {
            case Decl.ClassDecl cd -> {
                Map<String, WType.TypeVarType> tvMap = buildTypeVarMap(cd.typeParams(), Map.of());
                if (cd.superClass() != null) {
                    WType sc = resolveCheckedType(cd.superClass(), tvMap);
                    if (!(sc instanceof WType.ClassType ct)) {
                        error(cd.superClass().pos(), "父類須為類別型別，不得為「" + sc.displayName() + "」");
                    } else {
                        TypeRegistry.TypeSymbol superSym = registry.getTypeSymbol(ct.qualifiedName());
                        if (superSym != null && superSym.kind == TypeRegistry.TypeKind.INTERFACE) {
                            error(cd.superClass().pos(), "類不可使用「承」繼承契約「" + ct.displayName() + "」，請改用「行」");
                        }
                        sym.superClass = ct;
                    }
                } else {
                    sym.superClass = WType.ClassType.OBJECT;
                }

                for (TypeRef iface : cd.interfaces()) {
                    WType it = resolveCheckedType(iface, tvMap);
                    if (!(it instanceof WType.ClassType ct)) {
                        error(iface.pos(), "實作目標須為契約型別");
                    } else {
                        TypeRegistry.TypeSymbol iSym = registry.getTypeSymbol(ct.qualifiedName());
                        if (iSym != null && iSym.kind != TypeRegistry.TypeKind.INTERFACE) {
                            error(iface.pos(), "「行」後須為契約（interface），但「" + ct.displayName() + "」為類別");
                        }
                        sym.interfaces.add(ct);
                    }
                }

                for (Decl.FieldDecl f : cd.fields()) {
                    if (sym.fields.containsKey(f.name())) {
                        error(f.pos(), "類「" + cd.name() + "」中重複宣告欄位「" + f.name() + "」");
                    }
                    WType ft = resolveCheckedType(f.type(), tvMap);
                    if (ft.isVoid()) {
                        error(f.pos(), "欄位「" + f.name() + "」型別不可為虛(void)");
                    }
                    sym.fields.put(f.name(), new TypeRegistry.FieldSymbol(f.name(), ft, f.modifiers(), f.initializer() != null));
                }

                if (cd.constructors().isEmpty()) {
                    sym.constructors.add(new TypeRegistry.CtorSymbol(List.of(), false));
                } else {
                    for (Decl.ConstructorDecl c : cd.constructors()) {
                        List<WType> pts = c.params().stream()
                                .map(p -> resolveCheckedType(p.type(), tvMap))
                                .toList();
                        sym.constructors.add(new TypeRegistry.CtorSymbol(pts, false));
                    }
                }

                for (Decl.MethodDecl m : cd.methods()) {
                    sym.addMethod(buildMethodSymbol(m, tvMap, m.modifiers().contains(Modifier.STATIC)));
                }
            }
            case Decl.InterfaceDecl id -> {
                Map<String, WType.TypeVarType> tvMap = buildTypeVarMap(id.typeParams(), Map.of());
                for (TypeRef sup : id.superInterfaces()) {
                    WType st = resolveCheckedType(sup, tvMap);
                    if (st instanceof WType.ClassType ct) {
                        sym.interfaces.add(ct);
                    } else {
                        error(sup.pos(), "契約父型別須為契約");
                    }
                }
                for (Decl.MethodDecl m : id.methods()) {
                    sym.addMethod(buildMethodSymbol(m, tvMap, m.modifiers().contains(Modifier.STATIC)));
                }
            }
            case Decl.EnumDecl ed -> {
                sym.superClass = new WType.ClassType("java.lang.Enum", List.of(new WType.ClassType(qname)));
                WType enumType = new WType.ClassType(qname);
                Set<Modifier> constMods = Set.of(Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL);
                for (String cName : ed.constants()) {
                    if (sym.fields.containsKey(cName)) {
                        error(ed.pos(), "列舉「" + ed.name() + "」重複定義常數「" + cName + "」");
                    }
                    sym.fields.put(cName, new TypeRegistry.FieldSymbol(cName, enumType, constMods, true));
                }
                sym.addMethod(new TypeRegistry.MethodSymbol("名", "name", List.of(), List.of(), WType.ClassType.STRING, false, false, false));
                sym.addMethod(new TypeRegistry.MethodSymbol("序", "ordinal", List.of(), List.of(), WType.PrimitiveType.INT, false, false, false));
                sym.addMethod(new TypeRegistry.MethodSymbol("諸值", "values", List.of(), List.of(), new WType.ArrayType(enumType), true, false, false));
            }
        }
    }

    private TypeRegistry.MethodSymbol buildMethodSymbol(Decl.MethodDecl m, Map<String, WType.TypeVarType> classTv, boolean isStatic) {
        Map<String, WType.TypeVarType> tvMap = buildTypeVarMap(m.typeParams(), classTv);
        List<String> mTps = m.typeParams().stream().map(Decl.TypeParamDecl::name).toList();
        List<WType> pts = new ArrayList<>();
        for (Decl.ParamDecl p : m.params()) {
            WType pt = resolveCheckedType(p.type(), tvMap);
            if (pt.isVoid()) {
                error(p.pos(), "參數「" + p.name() + "」型別不可為虛(void)");
            }
            pts.add(pt);
        }
        WType ret = resolveCheckedType(m.returnType(), tvMap);
        for (TypeRef thr : m.throwsTypes()) {
            WType tt = resolveCheckedType(thr, tvMap);
            if (!registry.isAssignable(WType.ClassType.THROWABLE, tt)) {
                error(thr.pos(), "「可拋」型別「" + tt.displayName() + "」須繼承自可拋物(Throwable)");
            }
        }
        return new TypeRegistry.MethodSymbol(m.name(), m.name(), mTps, pts, ret, isStatic, m.isAbstractOrInterfaceSig(), false);
    }

    private void validateTypeHierarchy(Decl.TypeDecl td) {
        if (!(td instanceof Decl.ClassDecl cd)) return;
        String qname = qualifyUserName(cd.name());
        TypeRegistry.TypeSymbol sym = registry.getTypeSymbol(qname);
        if (sym == null) return;

        // Check inheritance cycle
        Set<String> seen = new HashSet<>();
        seen.add(qname);
        WType cur = sym.superClass;
        while (cur instanceof WType.ClassType ct) {
            if (!seen.add(ct.qualifiedName())) {
                error(cd.pos(), "偵測到循環繼承：類「" + cd.name() + "」");
                break;
            }
            TypeRegistry.TypeSymbol sup = registry.getTypeSymbol(ct.qualifiedName());
            cur = sup == null ? null : sup.superClass;
        }

        // Concrete class must implement all inherited abstract methods
        if (sym.kind == TypeRegistry.TypeKind.CLASS) {
            List<WType> selfArgs = cd.typeParams().stream()
                    .map(tp -> (WType) new WType.TypeVarType(tp.name(), List.of()))
                    .toList();
            WType.ClassType selfType = new WType.ClassType(qname, selfArgs);
            List<TypeRegistry.MethodSymbol> missing = registry.collectAllAbstractMethods(selfType);
            for (TypeRegistry.MethodSymbol m : missing) {
                error(cd.pos(), "類「" + cd.name() + "」非抽象類，但未實作抽象術「" + m.name() + "」（參數數：" + m.paramTypes().size() + "）");
            }
        }

        // Validate @Override methods
        for (Decl.MethodDecl m : cd.methods()) {
            if (m.modifiers().contains(Modifier.OVERRIDE)) {
                boolean foundInParent = false;
                if (sym.superClass instanceof WType.ClassType sc) {
                    if (hasMatchingMethod(sc, m.name(), m.params().size())) foundInParent = true;
                }
                for (WType iface : sym.interfaces) {
                    if (iface instanceof WType.ClassType ic && hasMatchingMethod(ic, m.name(), m.params().size())) {
                        foundInParent = true;
                    }
                }
                if (!foundInParent) {
                    error(m.pos(), "標註「覆」(@Override) 之術「" + m.name() + "」於父類或契約中未見對應宣告");
                }
            }
        }
    }

    private boolean hasMatchingMethod(WType.ClassType parent, String name, int argCount) {
        for (TypeRegistry.MethodSymbol m : registry.lookupMethods(parent, name)) {
            if (m.paramTypes().size() == argCount) return true;
        }
        return false;
    }

    // ==================== Pass 2: Body Checking ====================

    private void checkTypeBody(Decl.TypeDecl td) {
        if (td instanceof Decl.ClassDecl cd) {
            TypeRegistry.TypeSymbol sym = registry.getTypeSymbol(qualifyUserName(cd.name()));
            currentClass = sym;
            currentTypeVars = buildTypeVarMap(cd.typeParams(), Map.of());

            // Check field initializers
            for (Decl.FieldDecl f : cd.fields()) {
                if (f.initializer() != null) {
                    inStaticContext = f.modifiers().contains(Modifier.STATIC);
                    inConstructor = false;
                    WType fieldType = sym.fields.get(f.name()).type();
                    Scope fieldScope = new Scope(null);
                    WType initType = checkExpr(f.initializer(), fieldScope, fieldType);
                    if (!registry.isAssignable(fieldType, initType)) {
                        error(f.initializer().pos(), "欄位「" + f.name() + "」型別為「" + fieldType.displayName()
                                + "」，不得賦予「" + initType.displayName() + "」");
                    }
                }
            }

            // Check constructors
            for (Decl.ConstructorDecl c : cd.constructors()) {
                inStaticContext = false;
                inConstructor = true;
                currentReturnType = WType.VoidType.INSTANCE;
                Scope scope = new Scope(null);
                for (Decl.ParamDecl p : c.params()) {
                    WType pt = resolveCheckedType(p.type(), currentTypeVars);
                    scope.define(new VarSymbol(p.name(), pt, false, false));
                }
                checkStmtList(c.body(), scope);
            }

            // Check methods
            for (Decl.MethodDecl m : cd.methods()) {
                if (m.isAbstractOrInterfaceSig()) continue;
                Map<String, WType.TypeVarType> savedTvs = currentTypeVars;
                currentTypeVars = buildTypeVarMap(m.typeParams(), savedTvs);
                inStaticContext = m.modifiers().contains(Modifier.STATIC);
                inConstructor = false;
                currentReturnType = resolveCheckedType(m.returnType(), currentTypeVars);

                Scope scope = new Scope(null);
                for (Decl.ParamDecl p : m.params()) {
                    WType pt = resolveCheckedType(p.type(), currentTypeVars);
                    scope.define(new VarSymbol(p.name(), pt, false, false));
                }
                checkStmtList(m.body(), scope);
                if (!currentReturnType.isVoid() && !definitelyReturnsOrThrows(m.body())) {
                    error(m.pos(), "術「" + m.name() + "」宣告返值「" + currentReturnType.displayName() + "」，但並非所有路徑皆有「乃得」返值");
                }
                currentTypeVars = savedTvs;
            }
            currentClass = null;
        } else if (td instanceof Decl.InterfaceDecl id) {
            TypeRegistry.TypeSymbol sym = registry.getTypeSymbol(qualifyUserName(id.name()));
            currentClass = sym;
            currentTypeVars = buildTypeVarMap(id.typeParams(), Map.of());
            for (Decl.MethodDecl m : id.methods()) {
                if (m.isAbstractOrInterfaceSig()) continue;
                Map<String, WType.TypeVarType> savedTvs = currentTypeVars;
                currentTypeVars = buildTypeVarMap(m.typeParams(), savedTvs);
                inStaticContext = m.modifiers().contains(Modifier.STATIC);
                inConstructor = false;
                currentReturnType = resolveCheckedType(m.returnType(), currentTypeVars);
                Scope scope = new Scope(null);
                for (Decl.ParamDecl p : m.params()) {
                    scope.define(new VarSymbol(p.name(), resolveCheckedType(p.type(), currentTypeVars), false, false));
                }
                checkStmtList(m.body(), scope);
                currentTypeVars = savedTvs;
            }
            currentClass = null;
        }
    }

    private void checkTopLevelFunction(Decl.MethodDecl fn) {
        currentClass = null;
        currentTypeVars = buildTypeVarMap(fn.typeParams(), Map.of());
        inStaticContext = true;
        inConstructor = false;
        currentReturnType = resolveCheckedType(fn.returnType(), currentTypeVars);

        Scope scope = new Scope(null);
        for (Decl.ParamDecl p : fn.params()) {
            WType pt = resolveCheckedType(p.type(), currentTypeVars);
            scope.define(new VarSymbol(p.name(), pt, false, false));
        }
        checkStmtList(fn.body(), scope);
        if (!currentReturnType.isVoid() && !definitelyReturnsOrThrows(fn.body())) {
            error(fn.pos(), "術「" + fn.name() + "」宣告返值「" + currentReturnType.displayName() + "」，但並非所有路徑皆有「乃得」返值");
        }
    }

    // ==================== Statements ====================

    private void checkStmtList(List<Stmt> stmts, Scope scope) {
        for (Stmt stmt : stmts) {
            checkStmt(stmt, scope);
        }
    }

    private void checkStmt(Stmt stmt, Scope scope) {
        switch (stmt) {
            case Stmt.VarDeclStmt vd -> {
                if (scope.isDefinedLocally(vd.name())) {
                    error(vd.pos(), "重複宣告區域變數「" + vd.name() + "」");
                }
                WType resolvedType;
                if (vd.type() != null) {
                    resolvedType = resolveCheckedType(vd.type(), currentTypeVars);
                    if (resolvedType.isVoid()) {
                        error(vd.pos(), "變數「" + vd.name() + "」型別不可為虛(void)");
                        resolvedType = WType.ClassType.OBJECT;
                    }
                    if (vd.initializer() != null) {
                        WType initType = checkExpr(vd.initializer(), scope, resolvedType);
                        if (!registry.isAssignable(resolvedType, initType)) {
                            error(vd.initializer().pos(), "型別不符：變數「" + vd.name() + "」宣告為「"
                                    + resolvedType.displayName() + "」，不可賦予「" + initType.displayName() + "」");
                        }
                    }
                } else {
                    // Inferred from initializer (e.g. 加「甲」以「乙」。名之曰「丙」。)
                    WType initType = checkExpr(vd.initializer(), scope, null);
                    if (initType.isVoid()) {
                        error(vd.pos(), "無返值(void)之表達式不可命名為變數「" + vd.name() + "」");
                        resolvedType = WType.ClassType.OBJECT;
                    } else if (initType instanceof WType.NullType) {
                        error(vd.pos(), "無法自「無(null)」推論變數「" + vd.name() + "」之靜態型別，請明示型別");
                        resolvedType = WType.ClassType.OBJECT;
                    } else {
                        resolvedType = initType;
                    }
                }
                checked.setResolvedVarType(vd, resolvedType);
                scope.define(new VarSymbol(vd.name(), resolvedType, vd.isFinal(), false));
                scope.lastItName = vd.name();
                scope.lastItType = resolvedType;
            }
            case Stmt.AssignStmt as -> {
                WType targetType = checkAssignableTarget(as.target(), scope);
                WType valType = checkExpr(as.value(), scope, targetType);
                if (targetType != null && !registry.isAssignable(targetType, valType)) {
                    error(as.pos(), "型別不符：目標型別為「" + targetType.displayName()
                            + "」，不可賦予「" + valType.displayName() + "」");
                }
            }
            case Stmt.ExprStmt es -> {
                WType et = checkExpr(es.expr(), scope, null);
                if (!et.isVoid() && !(et instanceof WType.NullType)) {
                    String tempName = "_其" + (++tempCounter);
                    checked.setImplicitItTemp(es, tempName);
                    scope.lastItName = tempName;
                    scope.lastItType = et;
                }
            }
            case Stmt.PrintStmt ps -> {
                if (ps.expr() != null) {
                    WType et = checkExpr(ps.expr(), scope, null);
                    if (et.isVoid()) {
                        error(ps.pos(), "不可輸出無返值(void)之表達式");
                    }
                } else {
                    String target = scope.lastItName != null ? scope.lastItName : scope.lastDeclaredVar;
                    if (target == null) {
                        error(ps.pos(), "「書之」之前無可供輸出之值");
                    } else {
                        checked.setPrintItTarget(ps, target);
                    }
                }
            }
            case Stmt.ReturnStmt rs -> {
                if (rs.value() == null) {
                    if (!currentReturnType.isVoid()) {
                        error(rs.pos(), "術宣告返值「" + currentReturnType.displayName() + "」，不可使用「乃歸空」");
                    }
                } else {
                    if (currentReturnType.isVoid()) {
                        error(rs.pos(), "無返值(void)之術不可使用「乃得」回傳數值");
                    } else {
                        WType rt = checkExpr(rs.value(), scope, currentReturnType);
                        if (!registry.isAssignable(currentReturnType, rt)) {
                            error(rs.pos(), "返值型別不符：預期「" + currentReturnType.displayName()
                                    + "」，實際為「" + rt.displayName() + "」");
                        }
                    }
                }
            }
            case Stmt.IfStmt is -> {
                for (Stmt.IfBranch br : is.branches()) {
                    WType ct = checkExpr(br.condition(), scope, WType.PrimitiveType.BOOLEAN);
                    if (!ct.isBoolean()) {
                        error(br.condition().pos(), "條件判斷須為爻(boolean)型別，實際為「" + ct.displayName() + "」");
                    }
                    checkStmtList(br.body(), new Scope(scope));
                }
                if (!is.elseBody().isEmpty()) {
                    checkStmtList(is.elseBody(), new Scope(scope));
                }
            }
            case Stmt.WhileStmt ws -> {
                WType ct = checkExpr(ws.condition(), scope, WType.PrimitiveType.BOOLEAN);
                if (!ct.isBoolean()) {
                    error(ws.condition().pos(), "迴圈條件須為爻(boolean)型別，實際為「" + ct.displayName() + "」");
                }
                loopDepth++;
                checkStmtList(ws.body(), new Scope(scope));
                loopDepth--;
            }
            case Stmt.RepeatStmt rs -> {
                WType ct = checkExpr(rs.count(), scope, WType.PrimitiveType.INT);
                if (!ct.isIntegral()) {
                    error(rs.count().pos(), "「為是...遍」之次數須為整數型別，實際為「" + ct.displayName() + "」");
                }
                loopDepth++;
                checkStmtList(rs.body(), new Scope(scope));
                loopDepth--;
            }
            case Stmt.ForRangeStmt fr -> {
                WType st = checkExpr(fr.start(), scope, WType.PrimitiveType.INT);
                WType et = checkExpr(fr.end(), scope, WType.PrimitiveType.INT);
                if (!st.isIntegral() || !et.isIntegral()) {
                    error(fr.pos(), "「自...至...」之起止值須為整數型別");
                }
                Scope loopScope = new Scope(scope);
                loopScope.define(new VarSymbol(fr.varName(), WType.PrimitiveType.INT, false, false));
                loopDepth++;
                checkStmtList(fr.body(), loopScope);
                loopDepth--;
            }
            case Stmt.ForEachStmt fe -> {
                WType iterType = checkExpr(fe.iterable(), scope, null);
                WType elemType = registry.resolveIterableElementType(iterType);
                if (elemType == null) {
                    error(fe.iterable().pos(), "「凡...中之...」目標型別「" + iterType.displayName() + "」非陣列亦未實作 Iterable");
                    elemType = WType.ClassType.OBJECT;
                }
                WType varType;
                if (fe.elementType() != null) {
                    varType = resolveCheckedType(fe.elementType(), currentTypeVars);
                    if (!registry.isAssignable(varType, elemType)) {
                        error(fe.pos(), "迭代變數「" + fe.varName() + "」型別「" + varType.displayName()
                                + "」與集合元素型別「" + elemType.displayName() + "」不相容");
                    }
                } else {
                    varType = elemType;
                }
                checked.setResolvedForEachType(fe, varType);
                Scope loopScope = new Scope(scope);
                loopScope.define(new VarSymbol(fe.varName(), varType, false, false));
                loopDepth++;
                checkStmtList(fe.body(), loopScope);
                loopDepth--;
            }
            case Stmt.SwitchStmt sw -> {
                WType selType = checkExpr(sw.selector(), scope, null);
                switchDepth++;
                for (Stmt.SwitchCase c : sw.cases()) {
                    WType lt = checkExpr(c.label(), scope, selType);
                    if (!registry.isAssignable(selType, lt) && !registry.isAssignable(lt, selType)) {
                        error(c.label().pos(), "「若為」分支值型別「" + lt.displayName()
                                + "」與「察」對象型別「" + selType.displayName() + "」不相容");
                    }
                    checkStmtList(c.body(), new Scope(scope));
                }
                if (!sw.defaultBody().isEmpty()) {
                    checkStmtList(sw.defaultBody(), new Scope(scope));
                }
                switchDepth--;
            }
            case Stmt.BreakStmt bs -> {
                if (loopDepth == 0 && switchDepth == 0) {
                    error(bs.pos(), "「乃止」(break) 僅可用於迴圈或「察...之象」之中");
                }
            }
            case Stmt.ContinueStmt cs -> {
                if (loopDepth == 0) {
                    error(cs.pos(), "「乃續」(continue) 僅可用於迴圈之中");
                }
            }
            case Stmt.TryStmt ts -> {
                checkStmtList(ts.tryBody(), new Scope(scope));
                for (Stmt.CatchClause cc : ts.catches()) {
                    WType et = resolveCheckedType(cc.exceptionType(), currentTypeVars);
                    if (!registry.isAssignable(WType.ClassType.THROWABLE, et)) {
                        error(cc.pos(), "「捕」之型別「" + et.displayName() + "」須繼承自可拋物(Throwable)");
                    }
                    Scope cScope = new Scope(scope);
                    cScope.define(new VarSymbol(cc.varName(), et, false, false));
                    checkStmtList(cc.body(), cScope);
                }
                if (!ts.finallyBody().isEmpty()) {
                    checkStmtList(ts.finallyBody(), new Scope(scope));
                }
            }
            case Stmt.ThrowStmt th -> {
                WType et = checkExpr(th.expr(), scope, WType.ClassType.THROWABLE);
                if (!registry.isAssignable(WType.ClassType.THROWABLE, et)) {
                    error(th.pos(), "「拋」之對象型別「" + et.displayName() + "」須繼承自可拋物(Throwable)");
                }
            }
            case Stmt.SuperCtorCallStmt sc -> {
                if (!inConstructor) {
                    error(sc.pos(), "「呼父造」僅可用於建構子（「造」）之中");
                }
                for (Expr arg : sc.args()) {
                    checkExpr(arg, scope, null);
                }
            }
        }
    }

    private WType checkAssignableTarget(Expr target, Scope scope) {
        if (target instanceof Expr.VarRef vr) {
            VarSymbol v = scope.lookup(vr.name());
            if (v != null) {
                if (v.isFinal()) {
                    error(vr.pos(), "常數（final）變數「" + vr.name() + "」不可重新賦值");
                }
                checked.setExprType(vr, v.type());
                return v.type();
            }
            // Check class field
            if (currentClass != null) {
                TypeRegistry.FieldSymbol fs = registry.lookupField(new WType.ClassType(currentClass.qualifiedName), vr.name());
                if (fs != null) {
                    if (fs.modifiers().contains(Modifier.FINAL) && !inConstructor) {
                        error(vr.pos(), "常數（final）欄位「" + vr.name() + "」不可重新賦值");
                    }
                    checked.setExprType(vr, fs.type());
                    return fs.type();
                }
            }
            error(vr.pos(), "未宣告之變數或欄位「" + vr.name() + "」");
            return null;
        }
        if (target instanceof Expr.MemberAccess ma) {
            WType recv = checkExpr(ma.target(), scope, null);
            if (recv instanceof WType.ClassType ct) {
                TypeRegistry.FieldSymbol fs = registry.lookupField(ct, ma.memberName());
                if (fs == null) {
                    error(ma.pos(), "型別「" + ct.displayName() + "」無欄位「" + ma.memberName() + "」");
                    return null;
                }
                if (fs.modifiers().contains(Modifier.FINAL) && !(inConstructor && ma.target() instanceof Expr.ThisExpr)) {
                    error(ma.pos(), "常數（final）欄位「" + ma.memberName() + "」不可重新賦值");
                }
                checked.setExprType(ma, fs.type());
                return fs.type();
            }
            error(ma.pos(), "型別「" + recv.displayName() + "」無成員欄位「" + ma.memberName() + "」");
            return null;
        }
        if (target instanceof Expr.ArrayIndex ai) {
            return checkExpr(ai, scope, null);
        }
        error(target.pos(), "此表達式不可作為賦值目標");
        return null;
    }

    // ==================== Expressions ====================

    private WType checkExpr(Expr expr, Scope scope, WType expectedType) {
        WType result = switch (expr) {
            case Expr.IntLit ignored -> WType.PrimitiveType.INT;
            case Expr.LongLit ignored -> WType.PrimitiveType.LONG;
            case Expr.DoubleLit ignored -> WType.PrimitiveType.DOUBLE;
            case Expr.FloatLit ignored -> WType.PrimitiveType.FLOAT;
            case Expr.BoolLit ignored -> WType.PrimitiveType.BOOLEAN;
            case Expr.CharLit ignored -> WType.PrimitiveType.CHAR;
            case Expr.StringLit ignored -> WType.ClassType.STRING;
            case Expr.NullLit ignored -> WType.NullType.INSTANCE;
            case Expr.ThisExpr te -> {
                if (currentClass == null || inStaticContext) {
                    error(te.pos(), "靜態或頂層環境中不可使用「己」(this)");
                    yield WType.ClassType.OBJECT;
                }
                yield selfClassType();
            }
            case Expr.SuperExpr se -> {
                if (currentClass == null || inStaticContext || currentClass.superClass == null) {
                    error(se.pos(), "此處不可使用「父」(super)");
                    yield WType.ClassType.OBJECT;
                }
                yield currentClass.superClass;
            }
            case Expr.ItExpr it -> {
                if (scope.lastItName == null) {
                    error(it.pos(), "此處無可參照之隱含值「其」");
                    yield WType.ClassType.OBJECT;
                }
                checked.setItBinding(it, scope.lastItName);
                yield scope.lastItType;
            }
            case Expr.VarRef vr -> checkVarRef(vr, scope);
            case Expr.MemberAccess ma -> checkMemberAccess(ma, scope);
            case Expr.ArrayIndex ai -> checkArrayIndex(ai, scope);
            case Expr.ArrayLength al -> checkArrayLength(al, scope);
            case Expr.UnaryExpr ue -> checkUnary(ue, scope);
            case Expr.BinaryExpr be -> checkBinary(be, scope);
            case Expr.InstanceOfExpr io -> {
                WType lt = checkExpr(io.expr(), scope, null);
                WType rt = resolveCheckedType(io.type(), currentTypeVars);
                if (!lt.isReference() || !rt.isReference()) {
                    error(io.pos(), "「屬」(instanceof) 僅適用於參照型別");
                }
                yield WType.PrimitiveType.BOOLEAN;
            }
            case Expr.CastExpr ce -> {
                checkExpr(ce.expr(), scope, null);
                yield resolveCheckedType(ce.targetType(), currentTypeVars);
            }
            case Expr.CallExpr call -> checkCall(call, scope, expectedType);
            case Expr.NewExpr ne -> checkNew(ne, scope);
            case Expr.NewArrayExpr na -> checkNewArray(na, scope);
            case Expr.LambdaExpr le -> checkLambda(le, scope, expectedType);
        };
        checked.setExprType(expr, result);
        return result;
    }

    private WType.ClassType selfClassType() {
        List<WType> args = currentClass.typeParamNames.stream()
                .map(n -> (WType) currentTypeVars.getOrDefault(n, new WType.TypeVarType(n, List.of())))
                .toList();
        return new WType.ClassType(currentClass.qualifiedName, args);
    }

    private WType checkVarRef(Expr.VarRef vr, Scope scope) {
        VarSymbol v = scope.lookup(vr.name());
        if (v != null) return v.type();

        if (currentClass != null) {
            TypeRegistry.FieldSymbol fs = registry.lookupField(selfClassType(), vr.name());
            if (fs != null) {
                if (inStaticContext && !fs.modifiers().contains(Modifier.STATIC)) {
                    error(vr.pos(), "靜態環境不可直接存取非靜態欄位「" + vr.name() + "」");
                }
                return fs.type();
            }
        }

        // Might be a class / enum / stdlib name used as static receiver (e.g. 算學, 標準, 季節)
        String qname = registry.resolveQualifiedName(vr.name());
        if (registry.getTypeSymbol(qname) != null) {
            WType.ClassType ct = new WType.ClassType(qname);
            checked.setStaticTypeRef(vr, ct.toJavaSource());
            return ct;
        }

        error(vr.pos(), "未宣告之變數、欄位或型別「" + vr.name() + "」");
        return WType.ClassType.OBJECT;
    }

    private WType checkMemberAccess(Expr.MemberAccess ma, Scope scope) {
        WType recv = checkExpr(ma.target(), scope, null);
        if (recv instanceof WType.ClassType ct) {
            TypeRegistry.FieldSymbol fs = registry.lookupField(ct, ma.memberName());
            if (fs != null) {
                return fs.type();
            }
            error(ma.pos(), "型別「" + ct.displayName() + "」無成員欄位「" + ma.memberName() + "」");
            return WType.ClassType.OBJECT;
        }
        error(ma.pos(), "型別「" + recv.displayName() + "」不支援成員存取「之" + ma.memberName() + "」");
        return WType.ClassType.OBJECT;
    }

    private WType checkArrayIndex(Expr.ArrayIndex ai, Scope scope) {
        WType arr = checkExpr(ai.array(), scope, null);
        WType idx = checkExpr(ai.index(), scope, WType.PrimitiveType.INT);
        if (!idx.isIntegral()) {
            error(ai.index().pos(), "陣列索引須為整數型別，實際為「" + idx.displayName() + "」");
        }
        if (arr instanceof WType.ArrayType at) {
            return at.elementType();
        }
        error(ai.pos(), "型別「" + arr.displayName() + "」非陣列，不可使用「之位」索引（列請改用「呼...之「取」於...」）");
        return WType.ClassType.OBJECT;
    }

    private WType checkArrayLength(Expr.ArrayLength al, Scope scope) {
        WType arr = checkExpr(al.array(), scope, null);
        if (arr instanceof WType.ArrayType) {
            return WType.PrimitiveType.INT;
        }
        if (arr.isString()) {
            return WType.PrimitiveType.INT;
        }
        if (arr instanceof WType.ClassType ct) {
            List<TypeRegistry.MethodSymbol> ms = registry.lookupMethods(ct, "長");
            if (ms.stream().anyMatch(m -> m.paramTypes().isEmpty())) {
                return WType.PrimitiveType.INT;
            }
        }
        error(al.pos(), "型別「" + arr.displayName() + "」不支援「之長」");
        return WType.PrimitiveType.INT;
    }

    private WType checkUnary(Expr.UnaryExpr ue, Scope scope) {
        WType opType = checkExpr(ue.operand(), scope, null);
        return switch (ue.op()) {
            case NEG -> {
                WType.PrimitiveType u = opType.unboxed();
                if (u == null || !u.isNumeric()) {
                    error(ue.pos(), "「負」運算須用於數值型別，實際為「" + opType.displayName() + "」");
                    yield WType.PrimitiveType.INT;
                }
                yield (u == WType.PrimitiveType.BYTE || u == WType.PrimitiveType.SHORT || u == WType.PrimitiveType.CHAR)
                        ? WType.PrimitiveType.INT : u;
            }
            case NOT -> {
                WType.PrimitiveType u = opType.unboxed();
                if (u != WType.PrimitiveType.BOOLEAN) {
                    error(ue.pos(), "「非」運算須用於爻(boolean)型別，實際為「" + opType.displayName() + "」");
                }
                yield WType.PrimitiveType.BOOLEAN;
            }
        };
    }

    private WType checkBinary(Expr.BinaryExpr be, Scope scope) {
        WType lt = checkExpr(be.left(), scope, null);
        WType rt = checkExpr(be.right(), scope, null);

        return switch (be.op()) {
            case ADD -> {
                if (lt.isString() || rt.isString()) {
                    yield WType.ClassType.STRING;
                }
                yield promoteNumeric(lt, rt, be.pos(), "加");
            }
            case SUB, MUL, DIV, MOD -> promoteNumeric(lt, rt, be.pos(), be.op().name());
            case LT, GT, LE, GE -> {
                promoteNumeric(lt, rt, be.pos(), be.op().name());
                yield WType.PrimitiveType.BOOLEAN;
            }
            case EQ, NEQ -> {
                boolean numericCompat = lt.unboxed() != null && lt.unboxed().isNumeric()
                        && rt.unboxed() != null && rt.unboxed().isNumeric();
                boolean refCompat = (lt.isReference() && rt.isReference())
                        && (registry.isAssignable(lt, rt) || registry.isAssignable(rt, lt));
                boolean boolCompat = lt.unboxed() == WType.PrimitiveType.BOOLEAN && rt.unboxed() == WType.PrimitiveType.BOOLEAN;
                if (!numericCompat && !refCompat && !boolCompat) {
                    error(be.pos(), "不可比較不相容型別「" + lt.displayName() + "」與「" + rt.displayName() + "」");
                }
                yield WType.PrimitiveType.BOOLEAN;
            }
            case AND, OR -> {
                if (lt.unboxed() != WType.PrimitiveType.BOOLEAN || rt.unboxed() != WType.PrimitiveType.BOOLEAN) {
                    error(be.pos(), "邏輯運算「且」/「或」兩側須為爻(boolean)型別，實際為「"
                            + lt.displayName() + "」與「" + rt.displayName() + "」");
                }
                yield WType.PrimitiveType.BOOLEAN;
            }
        };
    }

    private WType promoteNumeric(WType lt, WType rt, SourcePos pos, String opName) {
        WType.PrimitiveType lu = lt.unboxed();
        WType.PrimitiveType ru = rt.unboxed();
        if (lu == null || !lu.isNumeric() || ru == null || !ru.isNumeric()) {
            error(pos, "算術或大小比較運算(" + opName + ")須用於數值型別，實際為「"
                    + lt.displayName() + "」與「" + rt.displayName() + "」");
            return WType.PrimitiveType.INT;
        }
        if (lu == WType.PrimitiveType.DOUBLE || ru == WType.PrimitiveType.DOUBLE) return WType.PrimitiveType.DOUBLE;
        if (lu == WType.PrimitiveType.FLOAT || ru == WType.PrimitiveType.FLOAT) return WType.PrimitiveType.FLOAT;
        if (lu == WType.PrimitiveType.LONG || ru == WType.PrimitiveType.LONG) return WType.PrimitiveType.LONG;
        return WType.PrimitiveType.INT;
    }

    private WType checkCall(Expr.CallExpr call, Scope scope, WType expectedType) {
        List<TypeRegistry.MethodSymbol> candidates;
        String targetDesc;

        if (call.receiver() == null) {
            candidates = new ArrayList<>();
            if (currentClass != null) {
                candidates.addAll(registry.lookupMethods(selfClassType(), call.methodName()));
            }
            candidates.addAll(topLevelFunctions.getOrDefault(call.methodName(), List.of()));
            targetDesc = "術「" + call.methodName() + "」";
        } else {
            WType recvType = checkExpr(call.receiver(), scope, null);
            WType.ClassType ct = toClassTypeForMember(recvType);
            if (ct == null) {
                error(call.pos(), "型別「" + recvType.displayName() + "」不支援呼叫方法「" + call.methodName() + "」");
                return WType.ClassType.OBJECT;
            }
            candidates = registry.lookupMethods(ct, call.methodName());
            targetDesc = "「" + ct.displayName() + "」之術「" + call.methodName() + "」";
        }

        if (candidates.isEmpty()) {
            error(call.pos(), "找不到" + targetDesc);
            return WType.ClassType.OBJECT;
        }

        // First evaluate non-lambda argument types
        WType[] argTypes = new WType[call.args().size()];
        for (int i = 0; i < call.args().size(); i++) {
            if (!(call.args().get(i) instanceof Expr.LambdaExpr)) {
                argTypes[i] = checkExpr(call.args().get(i), scope, null);
            }
        }

        // Find matching overload
        for (TypeRegistry.MethodSymbol m : candidates) {
            Map<String, WType> methodSubst = new HashMap<>();
            if (matchCallSignature(m, call.args(), argTypes, scope, methodSubst)) {
                checked.setResolvedJavaMethodName(call, m.javaName());
                WType ret = WType.substitute(m.returnType(), methodSubst);
                // If return type still contains unbound method type vars, infer from expectedType if available
                if (expectedType instanceof WType.ClassType ect && ret instanceof WType.ClassType rct
                        && ect.qualifiedName().equals(rct.qualifiedName())
                        && ect.typeArgs().size() == rct.typeArgs().size()) {
                    for (int i = 0; i < rct.typeArgs().size(); i++) {
                        if (rct.typeArgs().get(i) instanceof WType.TypeVarType tv && !methodSubst.containsKey(tv.name())) {
                            methodSubst.put(tv.name(), ect.typeArgs().get(i));
                        }
                    }
                    ret = WType.substitute(m.returnType(), methodSubst);
                }
                return ret;
            }
        }

        StringBuilder actualDesc = new StringBuilder();
        for (int i = 0; i < argTypes.length; i++) {
            if (i > 0) actualDesc.append("、");
            actualDesc.append(argTypes[i] != null ? argTypes[i].displayName() : "匿術");
        }
        error(call.pos(), "呼叫" + targetDesc + "時引數不符（實傳：" + (actualDesc.isEmpty() ? "無" : actualDesc) + "）");
        return candidates.getFirst().returnType();
    }

    private boolean matchCallSignature(
            TypeRegistry.MethodSymbol m,
            List<Expr> args,
            WType[] precomputedTypes,
            Scope scope,
            Map<String, WType> methodSubst
    ) {
        List<WType> formalParams = m.paramTypes();
        if (!m.isVarArgs() && args.size() != formalParams.size()) return false;
        if (m.isVarArgs() && args.size() < formalParams.size() - 1) return false;

        Set<String> methodTpSet = new HashSet<>(m.typeParamNames());

        // Pass A: Match non-lambda args and infer method type params
        for (int i = 0; i < args.size(); i++) {
            WType formal = getFormalParamType(formalParams, m.isVarArgs(), i);
            if (args.get(i) instanceof Expr.LambdaExpr) continue;
            WType actual = precomputedTypes[i];
            if (!unifyAndCheckArg(formal, actual, methodTpSet, methodSubst)) {
                return false;
            }
        }

        // Pass B: Check lambda args with contextual functional interface type
        for (int i = 0; i < args.size(); i++) {
            if (args.get(i) instanceof Expr.LambdaExpr le) {
                WType formal = WType.substitute(getFormalParamType(formalParams, m.isVarArgs(), i), methodSubst);
                TypeRegistry.MethodSymbol sam = registry.findFunctionalInterfaceMethod(formal);
                if (sam == null || sam.paramTypes().size() != le.paramNames().size()) {
                    return false;
                }
                WType lambdaRet = checkLambdaAgainstSam(le, sam, scope);
                if (sam.returnType() instanceof WType.TypeVarType rtv && methodTpSet.contains(rtv.name())) {
                    methodSubst.put(rtv.name(), lambdaRet.boxed());
                } else if (!sam.returnType().isVoid() && !registry.isAssignable(sam.returnType(), lambdaRet)) {
                    return false;
                }
                checked.setExprType(le, WType.substitute(formal, methodSubst));
            }
        }
        return true;
    }

    private WType getFormalParamType(List<WType> formalParams, boolean isVarArgs, int index) {
        if (isVarArgs && index >= formalParams.size() - 1) {
            WType last = formalParams.getLast();
            if (last instanceof WType.ArrayType at) {
                return at.elementType();
            }
        }
        return formalParams.get(index);
    }

    private boolean unifyAndCheckArg(WType formal, WType actual, Set<String> methodTpSet, Map<String, WType> methodSubst) {
        WType substFormal = WType.substitute(formal, methodSubst);
        if (substFormal instanceof WType.TypeVarType tv && methodTpSet.contains(tv.name())) {
            methodSubst.put(tv.name(), actual.isPrimitive() ? actual.boxed() : actual);
            return true;
        }
        return registry.isAssignable(substFormal, actual);
    }

    private WType checkNew(Expr.NewExpr ne, Scope scope) {
        WType t = resolveCheckedType(ne.type(), currentTypeVars);
        if (!(t instanceof WType.ClassType ct)) {
            error(ne.pos(), "「新造」僅可用於類別型別，不得用於「" + t.displayName() + "」");
            return t;
        }
        TypeRegistry.TypeSymbol sym = registry.getTypeSymbol(ct.qualifiedName());
        if (sym == null) {
            error(ne.pos(), "未知之類別「" + ct.displayName() + "」");
            return ct;
        }
        if (sym.kind == TypeRegistry.TypeKind.INTERFACE || sym.kind == TypeRegistry.TypeKind.ABSTRACT_CLASS
                || sym.kind == TypeRegistry.TypeKind.ENUM) {
            error(ne.pos(), "不可直接「新造」契約、抽象類或列舉「" + ct.displayName() + "」");
            return ct;
        }

        // Check argument types against constructors
        WType[] argTypes = new WType[ne.args().size()];
        for (int i = 0; i < ne.args().size(); i++) {
            if (!(ne.args().get(i) instanceof Expr.LambdaExpr)) {
                argTypes[i] = checkExpr(ne.args().get(i), scope, null);
            }
        }
        Map<String, WType> subst = registry.buildSubstitution(sym, ct);

        for (TypeRegistry.CtorSymbol ctor : sym.constructors) {
            List<WType> pTypes = ctor.paramTypes().stream().map(pt -> WType.substitute(pt, subst)).toList();
            TypeRegistry.MethodSymbol asMethod = new TypeRegistry.MethodSymbol(
                    "<init>", "<init>", List.of(), pTypes, ct, false, false, ctor.isVarArgs());
            if (matchCallSignature(asMethod, ne.args(), argTypes, scope, new HashMap<>())) {
                return ct;
            }
        }
        error(ne.pos(), "類別「" + ct.displayName() + "」無符合引數之建構子");
        return ct;
    }

    private WType checkNewArray(Expr.NewArrayExpr na, Scope scope) {
        WType elemType = resolveCheckedType(na.elementType(), currentTypeVars);
        if (elemType.isVoid()) {
            error(na.pos(), "陣列元素型別不可為虛(void)");
        }
        if (na.length() != null) {
            WType lt = checkExpr(na.length(), scope, WType.PrimitiveType.INT);
            if (!lt.isIntegral()) {
                error(na.length().pos(), "陣列長度須為整數型別，實際為「" + lt.displayName() + "」");
            }
        } else {
            for (Expr e : na.elements()) {
                WType et = checkExpr(e, scope, elemType);
                if (!registry.isAssignable(elemType, et)) {
                    error(e.pos(), "陣列元素型別不符：預期「" + elemType.displayName() + "」，實際為「" + et.displayName() + "」");
                }
            }
        }
        return new WType.ArrayType(elemType);
    }

    private WType checkLambda(Expr.LambdaExpr le, Scope scope, WType expectedType) {
        if (expectedType == null) {
            error(le.pos(), "「匿術」須於具目標契約型別（如「判」「映」「受」「可運行」）之情境中使用");
            return WType.ClassType.OBJECT;
        }
        TypeRegistry.MethodSymbol sam = registry.findFunctionalInterfaceMethod(expectedType);
        if (sam == null) {
            error(le.pos(), "目標型別「" + expectedType.displayName() + "」非單一抽象方法之函數式契約");
            return expectedType;
        }
        if (sam.paramTypes().size() != le.paramNames().size()) {
            error(le.pos(), "「匿術」參數數（" + le.paramNames().size() + "）與契約要求（" + sam.paramTypes().size() + "）不符");
            return expectedType;
        }
        WType ret = checkLambdaAgainstSam(le, sam, scope);
        if (!sam.returnType().isVoid() && !registry.isAssignable(sam.returnType(), ret)) {
            error(le.pos(), "「匿術」返值型別「" + ret.displayName() + "」與契約要求「" + sam.returnType().displayName() + "」不符");
        }
        return expectedType;
    }

    private WType checkLambdaAgainstSam(Expr.LambdaExpr le, TypeRegistry.MethodSymbol sam, Scope parentScope) {
        Scope lambdaScope = new Scope(parentScope);
        for (int i = 0; i < le.paramNames().size(); i++) {
            lambdaScope.define(new VarSymbol(le.paramNames().get(i), sam.paramTypes().get(i), false, false));
        }
        WType savedRet = currentReturnType;
        currentReturnType = sam.returnType();
        try {
            if (le.bodyExpr() != null) {
                return checkExpr(le.bodyExpr(), lambdaScope, sam.returnType().isVoid() ? null : sam.returnType());
            } else {
                checkStmtList(le.bodyStmts(), lambdaScope);
                return sam.returnType();
            }
        } finally {
            currentReturnType = savedRet;
        }
    }

    private WType.ClassType toClassTypeForMember(WType t) {
        if (t instanceof WType.ClassType ct) return ct;
        if (t instanceof WType.TypeVarType tv) {
            WType er = tv.erasure();
            return er instanceof WType.ClassType ct ? ct : WType.ClassType.OBJECT;
        }
        if (t instanceof WType.PrimitiveType pt) {
            return (WType.ClassType) pt.boxed();
        }
        return null;
    }

    // ==================== Helpers ====================

    private WType resolveCheckedType(TypeRef ref, Map<String, WType.TypeVarType> tvMap) {
        WType t = registry.resolveTypeRef(ref, tvMap);
        if (t instanceof WType.ClassType ct) {
            TypeRegistry.TypeSymbol sym = registry.getTypeSymbol(ct.qualifiedName());
            if (sym == null) {
                error(ref.pos(), "未知之型別「" + ref + "」");
            } else if (!ct.typeArgs().isEmpty() && ct.typeArgs().size() != sym.typeParamNames.size()) {
                error(ref.pos(), "型別「" + ct.simpleName() + "」預期 " + sym.typeParamNames.size()
                        + " 個泛型引數，但實際提供 " + ct.typeArgs().size() + " 個");
            }
        }
        return t;
    }

    private boolean definitelyReturnsOrThrows(List<Stmt> stmts) {
        for (Stmt s : stmts) {
            if (s instanceof Stmt.ReturnStmt || s instanceof Stmt.ThrowStmt) return true;
            if (s instanceof Stmt.IfStmt is && !is.elseBody().isEmpty()) {
                boolean allReturn = is.branches().stream().allMatch(b -> definitelyReturnsOrThrows(b.body()))
                        && definitelyReturnsOrThrows(is.elseBody());
                if (allReturn) return true;
            }
            if (s instanceof Stmt.TryStmt ts) {
                if (definitelyReturnsOrThrows(ts.finallyBody())) return true;
                boolean tryAndCatches = definitelyReturnsOrThrows(ts.tryBody())
                        && ts.catches().stream().allMatch(c -> definitelyReturnsOrThrows(c.body()));
                if (tryAndCatches) return true;
            }
        }
        return false;
    }

    private void error(SourcePos pos, String message) {
        diagnostics.add(new Diagnostic(Diagnostic.Severity.ERROR, pos, message));
    }
}
