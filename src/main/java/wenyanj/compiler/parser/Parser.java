package wenyanj.compiler.parser;

import wenyanj.compiler.CompileException;
import wenyanj.compiler.Diagnostic;
import wenyanj.compiler.SourcePos;
import wenyanj.compiler.ast.Decl;
import wenyanj.compiler.ast.Expr;
import wenyanj.compiler.ast.Modifier;
import wenyanj.compiler.ast.Stmt;
import wenyanj.compiler.ast.TypeRef;
import wenyanj.compiler.lexer.Token;
import wenyanj.compiler.lexer.TokenType;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * 文言J 遞迴下降語法分析器。
 */
public final class Parser {
    private final List<Token> tokens;
    private int idx = 0;

    public Parser(List<Token> tokens) {
        this.tokens = tokens;
    }

    public Decl.CompilationUnit parseCompilationUnit() {
        SourcePos startPos = peek().pos();
        String packageName = null;
        List<Decl.ImportDecl> imports = new ArrayList<>();
        List<Decl.TypeDecl> typeDecls = new ArrayList<>();
        List<Decl.MethodDecl> topLevelFunctions = new ArrayList<>();
        List<Stmt> topLevelStmts = new ArrayList<>();

        skipCommas();
        if (check(TokenType.KW_PACKAGE)) {
            advance();
            packageName = expectName("包名");
        }

        while (!isAtEnd()) {
            skipCommas();
            if (isAtEnd()) break;

            if (check(TokenType.KW_IMPORT_OPEN)) {
                SourcePos p = advance().pos();
                String target = expectName("引入目標");
                expect(TokenType.KW_IMPORT_CLOSE, "預期「之書」以結束引入");
                imports.add(new Decl.ImportDecl(target, p));
                continue;
            }
            if (check(TokenType.KW_IMPORT)) {
                SourcePos p = advance().pos();
                String target = expectName("引入目標");
                imports.add(new Decl.ImportDecl(target, p));
                continue;
            }

            if (isTopLevelDeclStart()) {
                SourcePos p = peek().pos();
                Set<Modifier> mods = parseModifiers();
                if (check(TokenType.KW_CLASS)) {
                    typeDecls.add(parseClassDecl(mods, p));
                } else if (check(TokenType.KW_INTERFACE)) {
                    typeDecls.add(parseInterfaceDecl(mods, p));
                } else if (check(TokenType.KW_ENUM)) {
                    typeDecls.add(parseEnumDecl(mods, p));
                } else if (check(TokenType.KW_FUNC) || check(TokenType.KW_FUNC_DECL)) {
                    topLevelFunctions.add(parseMethodDecl(mods, false, true, p));
                } else {
                    throw error(peek(), "修飾詞後預期「類」、「契」、「列舉」或「術」");
                }
                continue;
            }

            // Otherwise, top-level statement(s)
            parseStatementsInto(topLevelStmts);
        }

        return new Decl.CompilationUnit(packageName, imports, typeDecls, topLevelFunctions, topLevelStmts, startPos);
    }

    private boolean isTopLevelDeclStart() {
        TokenType t = peek().type();
        if (t == TokenType.KW_CLASS || t == TokenType.KW_INTERFACE || t == TokenType.KW_ENUM
                || t == TokenType.KW_FUNC || t == TokenType.KW_FUNC_DECL) {
            return true;
        }
        if (isModifierToken(t)) {
            int look = idx;
            while (look < tokens.size() && isModifierToken(tokens.get(look).type())) {
                look++;
            }
            if (look < tokens.size()) {
                TokenType after = tokens.get(look).type();
                return after == TokenType.KW_CLASS || after == TokenType.KW_INTERFACE
                        || after == TokenType.KW_ENUM || after == TokenType.KW_FUNC
                        || after == TokenType.KW_FUNC_DECL;
            }
        }
        return false;
    }

    private boolean isModifierToken(TokenType t) {
        return t == TokenType.KW_PUBLIC || t == TokenType.KW_PRIVATE || t == TokenType.KW_PROTECTED
                || t == TokenType.KW_STATIC || t == TokenType.KW_FINAL
                || t == TokenType.KW_ABSTRACT || t == TokenType.KW_OVERRIDE;
    }

    private Set<Modifier> parseModifiers() {
        Set<Modifier> mods = EnumSet.noneOf(Modifier.class);
        while (isModifierToken(peek().type())) {
            Token tok = advance();
            Modifier m = switch (tok.type()) {
                case KW_PUBLIC -> Modifier.PUBLIC;
                case KW_PRIVATE -> Modifier.PRIVATE;
                case KW_PROTECTED -> Modifier.PROTECTED;
                case KW_STATIC -> Modifier.STATIC;
                case KW_FINAL -> Modifier.FINAL;
                case KW_ABSTRACT -> Modifier.ABSTRACT;
                case KW_OVERRIDE -> Modifier.OVERRIDE;
                default -> throw error(tok, "非法修飾詞");
            };
            mods.add(m);
        }
        return mods;
    }

    // ==================== Type Declarations ====================

    private Decl.ClassDecl parseClassDecl(Set<Modifier> mods, SourcePos startPos) {
        expect(TokenType.KW_CLASS, "預期「類」");
        String name = expectName("類名");

        List<Decl.TypeParamDecl> typeParams = parseOptionalTypeParams();

        TypeRef superClass = null;
        if (match(TokenType.KW_EXTENDS)) {
            superClass = parseTypeRef();
        }

        List<TypeRef> interfaces = new ArrayList<>();
        if (match(TokenType.KW_IMPLEMENTS)) {
            interfaces.add(parseTypeRef());
            while (match(TokenType.COMMA) || isTypeRefStart()) {
                // Stop if next starts a class member or class end
                if (isClassMemberOrEndStart()) break;
                interfaces.add(parseTypeRef());
            }
        }

        List<Decl.FieldDecl> fields = new ArrayList<>();
        List<Decl.ConstructorDecl> constructors = new ArrayList<>();
        List<Decl.MethodDecl> methods = new ArrayList<>();

        while (!isAtEnd() && !check(TokenType.KW_END_PREFIX)) {
            skipCommas();
            if (check(TokenType.KW_END_PREFIX)) break;

            SourcePos mPos = peek().pos();
            Set<Modifier> memberMods = parseModifiers();

            if (check(TokenType.KW_CTOR)) {
                constructors.add(parseConstructorDecl(memberMods, name, mPos));
            } else if (check(TokenType.KW_FUNC) || check(TokenType.KW_FUNC_DECL)) {
                methods.add(parseMethodDecl(memberMods, false, false, mPos));
            } else if (check(TokenType.KW_VAR_HAVE) || check(TokenType.KW_HAVE)) {
                fields.addAll(parseFieldDecls(memberMods, mPos));
            } else {
                throw error(peek(), "類「" + name + "」中預期欄位宣告（「吾有」/「有」）、建構子（「造」）、方法（「術」）或「是謂」");
            }
        }

        expect(TokenType.KW_END_PREFIX, "預期「是謂」以結束類「" + name + "」");
        String endName = expectName("類名");
        if (!name.equals(endName)) {
            throw error(previous(), "類結尾名「" + endName + "」與宣告名「" + name + "」不符");
        }
        expect(TokenType.KW_END_CLASS, "預期「之類也」");

        return new Decl.ClassDecl(mods, name, typeParams, superClass, interfaces, fields, constructors, methods, startPos);
    }

    private boolean isClassMemberOrEndStart() {
        TokenType t = peek().type();
        return t == TokenType.KW_END_PREFIX || t == TokenType.KW_CTOR || t == TokenType.KW_FUNC
                || t == TokenType.KW_FUNC_DECL || t == TokenType.KW_VAR_HAVE || t == TokenType.KW_HAVE
                || isModifierToken(t);
    }

    private Decl.InterfaceDecl parseInterfaceDecl(Set<Modifier> mods, SourcePos startPos) {
        expect(TokenType.KW_INTERFACE, "預期「契」");
        String name = expectName("契約名");
        List<Decl.TypeParamDecl> typeParams = parseOptionalTypeParams();

        List<TypeRef> superInterfaces = new ArrayList<>();
        if (match(TokenType.KW_EXTENDS)) {
            superInterfaces.add(parseTypeRef());
            while (match(TokenType.COMMA) || (!isInterfaceMemberOrEndStart() && isTypeRefStart())) {
                if (isInterfaceMemberOrEndStart()) break;
                superInterfaces.add(parseTypeRef());
            }
        }

        List<Decl.MethodDecl> methods = new ArrayList<>();
        while (!isAtEnd() && !check(TokenType.KW_END_PREFIX)) {
            skipCommas();
            if (check(TokenType.KW_END_PREFIX)) break;
            SourcePos mPos = peek().pos();
            Set<Modifier> mMods = parseModifiers();
            methods.add(parseMethodDecl(mMods, true, false, mPos));
        }

        expect(TokenType.KW_END_PREFIX, "預期「是謂」以結束契「" + name + "」");
        String endName = expectName("契約名");
        if (!name.equals(endName)) {
            throw error(previous(), "契約結尾名「" + endName + "」與宣告名「" + name + "」不符");
        }
        expect(TokenType.KW_END_IFACE, "預期「之契也」");

        return new Decl.InterfaceDecl(mods, name, typeParams, superInterfaces, methods, startPos);
    }

    private boolean isInterfaceMemberOrEndStart() {
        TokenType t = peek().type();
        return t == TokenType.KW_END_PREFIX || t == TokenType.KW_FUNC || t == TokenType.KW_FUNC_DECL || isModifierToken(t);
    }

    private Decl.EnumDecl parseEnumDecl(Set<Modifier> mods, SourcePos startPos) {
        expect(TokenType.KW_ENUM, "預期「列舉」");
        String name = expectName("列舉名");
        List<String> constants = new ArrayList<>();

        while (!isAtEnd() && !check(TokenType.KW_END_PREFIX)) {
            skipCommas();
            if (check(TokenType.KW_END_PREFIX)) break;
            match(TokenType.KW_SAY); // optional 曰
            constants.add(expectName("列舉常數名"));
        }

        expect(TokenType.KW_END_PREFIX, "預期「是謂」以結束列舉「" + name + "」");
        String endName = expectName("列舉名");
        if (!name.equals(endName)) {
            throw error(previous(), "列舉結尾名「" + endName + "」與宣告名「" + name + "」不符");
        }
        expect(TokenType.KW_END_ENUM, "預期「之列舉也」");

        return new Decl.EnumDecl(mods, name, constants, startPos);
    }

    private List<Decl.TypeParamDecl> parseOptionalTypeParams() {
        List<Decl.TypeParamDecl> params = new ArrayList<>();
        if (!match(TokenType.KW_TYPE_PARAMS)) {
            return params;
        }
        expect(TokenType.LGEN, "「具型參」後預期「【」");
        do {
            SourcePos p = peek().pos();
            String tpName = expectName("型別參數名");
            List<TypeRef> bounds = new ArrayList<>();
            if (match(TokenType.KW_EXTENDS)) {
                bounds.add(parseTypeRef());
                while (match(TokenType.KW_AND)) {
                    bounds.add(parseTypeRef());
                }
            }
            params.add(new Decl.TypeParamDecl(tpName, bounds, p));
        } while (match(TokenType.COMMA));
        expect(TokenType.RGEN, "型別參數列預期「】」閉合");
        return params;
    }

    // ==================== Fields, Constructors, Methods ====================

    private List<Decl.FieldDecl> parseFieldDecls(Set<Modifier> mods, SourcePos startPos) {
        if (!match(TokenType.KW_VAR_HAVE)) {
            expect(TokenType.KW_HAVE, "預期「吾有」或「有」");
        }
        Set<Modifier> effectiveMods = EnumSet.copyOf(mods);
        if (match(TokenType.KW_FINAL)) {
            effectiveMods.add(Modifier.FINAL);
        }

        int count = 1;
        if (check(TokenType.INT_LIT)) {
            count = (Integer) advance().literalValue();
            if (match(TokenType.KW_FINAL)) {
                effectiveMods.add(Modifier.FINAL);
            }
        }
        TypeRef type = parseTypeRef();

        // Check shorthand: 有整「名」[曰/乃 expr]
        if (count == 1 && check(TokenType.IDENT)) {
            String fieldName = advance().text();
            Expr init = null;
            if (match(TokenType.KW_SAY) || match(TokenType.KW_IS_EXPR)) {
                init = parseExpr();
            }
            return List.of(new Decl.FieldDecl(effectiveMods, type, fieldName, init, startPos));
        }

        List<Expr> inits = new ArrayList<>();
        while (check(TokenType.KW_SAY) || check(TokenType.KW_IS_EXPR)) {
            advance();
            inits.add(parseExpr());
        }

        expect(TokenType.KW_NAMED, "欄位宣告預期「名之曰」");
        List<String> names = new ArrayList<>();
        names.add(expectName("欄位名"));
        while (names.size() < count && match(TokenType.KW_SAY)) {
            names.add(expectName("欄位名"));
        }
        if (names.size() != count) {
            throw error(peek(), "宣告 " + count + " 個欄位，但僅命名 " + names.size() + " 個");
        }
        if (!inits.isEmpty() && inits.size() != count) {
            throw error(peek(), "欄位初始值數量（" + inits.size() + "）與宣告數（" + count + "）不符");
        }

        List<Decl.FieldDecl> result = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            Expr init = inits.isEmpty() ? null : inits.get(i);
            result.add(new Decl.FieldDecl(effectiveMods, type, names.get(i), init, startPos));
        }
        return result;
    }

    private Decl.ConstructorDecl parseConstructorDecl(Set<Modifier> mods, String className, SourcePos startPos) {
        expect(TokenType.KW_CTOR, "預期「造」");
        List<Decl.ParamDecl> params = parseOptionalParams();
        List<TypeRef> throwsTypes = parseOptionalThrows();
        expect(TokenType.KW_CTOR_BODY, "建構子預期「乃行是造曰」");
        List<Stmt> body = parseBlockUntil(TokenType.KW_END_PREFIX);
        expect(TokenType.KW_END_PREFIX, "預期「是謂」以結束建構子");
        String endName = expectName("類名");
        if (!className.equals(endName)) {
            throw error(previous(), "建構子結尾名「" + endName + "」與類名「" + className + "」不符");
        }
        expect(TokenType.KW_END_CTOR, "預期「之造也」");
        return new Decl.ConstructorDecl(mods, className, params, throwsTypes, body, startPos);
    }

    private Decl.MethodDecl parseMethodDecl(Set<Modifier> mods, boolean inInterface, boolean isTopLevel, SourcePos startPos) {
        String name;
        List<Decl.TypeParamDecl> typeParams = List.of();

        if (match(TokenType.KW_FUNC_DECL)) {
            // Classic Wenyan: 吾有一術。[具型參【...】] 名之曰「名」。
            typeParams = parseOptionalTypeParams();
            expect(TokenType.KW_NAMED, "「吾有一術」後預期「名之曰」");
            name = expectName("術名");
        } else {
            expect(TokenType.KW_FUNC, "預期「術」");
            typeParams = parseOptionalTypeParams();
            if (match(TokenType.KW_NAMED)) {
                name = expectName("術名");
            } else {
                name = expectName("術名");
            }
        }

        match(TokenType.KW_WANT_RUN); // optional 欲行是術
        List<Decl.ParamDecl> params = parseOptionalParams();

        TypeRef returnType = new TypeRef.NamedType("虛", startPos);
        if (match(TokenType.KW_RETURNS)) {
            returnType = parseTypeRef();
        } else if (match(TokenType.KW_VOID_RET)) {
            returnType = new TypeRef.NamedType("虛", previous().pos());
        }

        List<TypeRef> throwsTypes = parseOptionalThrows();

        boolean isAbstract = mods.contains(Modifier.ABSTRACT);
        if ((inInterface || isAbstract) && !check(TokenType.KW_FUNC_BODY)) {
            return new Decl.MethodDecl(mods, typeParams, name, params, returnType, throwsTypes, List.of(), true, startPos);
        }

        expect(TokenType.KW_FUNC_BODY, "術「" + name + "」預期「乃行是術曰」");
        List<Stmt> body = parseBlockUntil(TokenType.KW_END_PREFIX);
        expect(TokenType.KW_END_PREFIX, "預期「是謂」以結束術「" + name + "」");
        String endName = expectName("術名");
        if (!name.equals(endName)) {
            throw error(previous(), "術結尾名「" + endName + "」與宣告名「" + name + "」不符");
        }
        expect(TokenType.KW_END_FUNC, "預期「之術也」");

        return new Decl.MethodDecl(mods, typeParams, name, params, returnType, throwsTypes, body, false, startPos);
    }

    private List<Decl.ParamDecl> parseOptionalParams() {
        List<Decl.ParamDecl> params = new ArrayList<>();
        if (!match(TokenType.KW_PARAMS)) {
            return params;
        }
        while (!isAtEnd() && !isParamListEnd()) {
            skipCommas();
            if (isParamListEnd()) break;

            if (check(TokenType.INT_LIT)) {
                // Classic counted parameter group: 必先得二數。曰「甲」。曰「乙」。
                int count = (Integer) advance().literalValue();
                TypeRef type = parseTypeRef();
                for (int i = 0; i < count; i++) {
                    match(TokenType.KW_SAY);
                    SourcePos p = peek().pos();
                    String pName = expectName("參數名");
                    params.add(new Decl.ParamDecl(type, pName, p));
                }
            } else {
                // Typed parameter: 整「甲」 or 「圓」「他」
                SourcePos p = peek().pos();
                TypeRef type = parseTypeRef();
                match(TokenType.KW_SAY);
                String pName = expectName("參數名");
                params.add(new Decl.ParamDecl(type, pName, p));
            }
        }
        return params;
    }

    private boolean isParamListEnd() {
        TokenType t = peek().type();
        return t == TokenType.KW_RETURNS || t == TokenType.KW_VOID_RET || t == TokenType.KW_THROWS
                || t == TokenType.KW_FUNC_BODY || t == TokenType.KW_CTOR_BODY
                || t == TokenType.KW_END_PREFIX || t == TokenType.KW_FUNC || t == TokenType.KW_FUNC_DECL
                || isModifierToken(t) || t == TokenType.EOF;
    }

    private List<TypeRef> parseOptionalThrows() {
        List<TypeRef> list = new ArrayList<>();
        if (!match(TokenType.KW_THROWS)) {
            return list;
        }
        list.add(parseTypeRef());
        while (match(TokenType.COMMA) || (!isThrowsListEnd() && isTypeRefStart())) {
            if (isThrowsListEnd()) break;
            list.add(parseTypeRef());
        }
        return list;
    }

    private boolean isThrowsListEnd() {
        TokenType t = peek().type();
        return t == TokenType.KW_FUNC_BODY || t == TokenType.KW_CTOR_BODY
                || t == TokenType.KW_END_PREFIX || t == TokenType.KW_FUNC
                || t == TokenType.KW_FUNC_DECL || isModifierToken(t) || t == TokenType.EOF;
    }

    // ==================== TypeRef ====================

    private boolean isTypeRefStart() {
        TokenType t = peek().type();
        return t == TokenType.TYPE_NAME || t == TokenType.IDENT || t == TokenType.KW_WILDCARD;
    }

    public TypeRef parseTypeRef() {
        SourcePos p = peek().pos();
        if (match(TokenType.KW_WILDCARD)) {
            if (match(TokenType.KW_EXTENDS)) {
                return new TypeRef.WildcardType(TypeRef.WildcardKind.EXTENDS, parseTypeRef(), p);
            }
            if (match(TokenType.KW_SUPER_BOUND)) {
                return new TypeRef.WildcardType(TypeRef.WildcardKind.SUPER, parseTypeRef(), p);
            }
            return new TypeRef.WildcardType(TypeRef.WildcardKind.UNBOUNDED, null, p);
        }

        String name;
        if (check(TokenType.TYPE_NAME) || check(TokenType.IDENT)) {
            name = advance().text();
        } else {
            throw error(peek(), "預期型別名稱，但遇到「" + peek().text() + "」");
        }

        if ("陣".equals(name)) {
            expect(TokenType.LGEN, "「陣」後預期「【」以指定元素型別");
            TypeRef elemType = parseTypeRef();
            expect(TokenType.RGEN, "陣列型別預期「】」閉合");
            return new TypeRef.ArrayType(elemType, p);
        }

        List<TypeRef> typeArgs = new ArrayList<>();
        if (match(TokenType.LGEN)) {
            if (!check(TokenType.RGEN)) {
                typeArgs.add(parseTypeRef());
                while (match(TokenType.COMMA)) {
                    typeArgs.add(parseTypeRef());
                }
            }
            expect(TokenType.RGEN, "泛型引數列預期「】」閉合");
        }
        return new TypeRef.NamedType(name, typeArgs, p);
    }

    // ==================== Statements ====================

    private List<Stmt> parseBlockUntil(TokenType... stopTokens) {
        List<Stmt> stmts = new ArrayList<>();
        while (!isAtEnd() && !checkAny(stopTokens)) {
            skipCommas();
            if (isAtEnd() || checkAny(stopTokens)) break;
            parseStatementsInto(stmts);
        }
        return stmts;
    }

    private void parseStatementsInto(List<Stmt> out) {
        skipCommas();
        Token t = peek();
        SourcePos p = t.pos();

        switch (t.type()) {
            case KW_VAR_HAVE, KW_HAVE -> parseLocalVarDecl(out);
            case KW_PAST -> out.add(parseAssignStmt());
            case KW_PRINT_IT -> {
                advance();
                out.add(new Stmt.PrintStmt(null, p));
            }
            case KW_PRINT -> {
                advance();
                Expr expr = parseExpr();
                out.add(new Stmt.PrintStmt(expr, p));
            }
            case KW_RETURN -> {
                advance();
                Expr val = parseExpr();
                out.add(new Stmt.ReturnStmt(val, p));
            }
            case KW_RETURN_VOID -> {
                advance();
                out.add(new Stmt.ReturnStmt(null, p));
            }
            case KW_IF -> out.add(parseIfStmt());
            case KW_WHILE -> out.add(parseWhileStmt());
            case KW_LOOP_FOREVER -> out.add(parseLoopForeverStmt());
            case KW_REPEAT -> out.add(parseRepeatStmt());
            case KW_FOR_FROM -> out.add(parseForRangeStmt());
            case KW_FOREACH -> out.add(parseForEachStmt());
            case KW_SWITCH -> out.add(parseSwitchStmt());
            case KW_BREAK -> {
                advance();
                out.add(new Stmt.BreakStmt(p));
            }
            case KW_CONTINUE -> {
                advance();
                out.add(new Stmt.ContinueStmt(p));
            }
            case KW_TRY -> out.add(parseTryStmt());
            case KW_THROW -> {
                advance();
                out.add(new Stmt.ThrowStmt(parseExpr(), p));
            }
            case KW_SUPER_CTOR -> {
                advance();
                List<Expr> args = new ArrayList<>();
                while (match(TokenType.KW_ARG)) {
                    args.add(parseExpr());
                }
                out.add(new Stmt.SuperCtorCallStmt(args, p));
            }
            default -> {
                // Expression statement, possibly chained with 名之曰「x」 or 書之
                Expr expr = parseExpr();
                if (match(TokenType.KW_NAMED)) {
                    String name = expectName("變數名");
                    out.add(new Stmt.VarDeclStmt(false, null, name, expr, p));
                } else if (match(TokenType.KW_PRINT_IT)) {
                    out.add(new Stmt.PrintStmt(expr, p));
                } else {
                    out.add(new Stmt.ExprStmt(expr, p));
                }
            }
        }
    }

    private void parseLocalVarDecl(List<Stmt> out) {
        SourcePos p = peek().pos();
        boolean isShortHave = match(TokenType.KW_HAVE);
        if (!isShortHave) {
            expect(TokenType.KW_VAR_HAVE, "預期「吾有」或「有」");
        }

        boolean isFinal = match(TokenType.KW_FINAL);

        int count = 1;
        if (check(TokenType.INT_LIT)) {
            count = (Integer) advance().literalValue();
            if (match(TokenType.KW_FINAL)) {
                isFinal = true;
            }
        }

        TypeRef type = parseTypeRef();

        // Shorthand 1: 有「整」「甲」。曰三。
        if (isShortHave && count == 1 && check(TokenType.IDENT) && !checkAhead(TokenType.KW_NAMED)) {
            String name = advance().text();
            Expr init = null;
            if (match(TokenType.KW_SAY) || match(TokenType.KW_IS_EXPR)) {
                init = parseExpr();
            }
            out.add(new Stmt.VarDeclStmt(isFinal, type, name, init, p));
            return;
        }

        // Shorthand 2: 有數三。名之曰「甲」。 (literal/expr directly after type without 曰)
        List<Expr> inits = new ArrayList<>();
        if (isShortHave && count == 1 && !check(TokenType.KW_SAY) && !check(TokenType.KW_IS_EXPR) && !check(TokenType.KW_NAMED)) {
            inits.add(parseExpr());
        } else {
            while (check(TokenType.KW_SAY) || check(TokenType.KW_IS_EXPR)) {
                advance();
                inits.add(parseExpr());
            }
        }

        if (match(TokenType.KW_NAMED)) {
            List<String> names = new ArrayList<>();
            names.add(expectName("變數名"));
            while (names.size() < count && match(TokenType.KW_SAY)) {
                names.add(expectName("變數名"));
            }
            if (names.size() != count) {
                throw error(peek(), "宣告 " + count + " 個變數，但命名了 " + names.size() + " 個");
            }
            if (!inits.isEmpty() && inits.size() != count) {
                throw error(peek(), "初始值數量（" + inits.size() + "）與變數宣告數（" + count + "）不符");
            }
            for (int i = 0; i < count; i++) {
                Expr init = inits.isEmpty() ? null : inits.get(i);
                out.add(new Stmt.VarDeclStmt(isFinal, type, names.get(i), init, p));
            }
        } else if (match(TokenType.KW_PRINT_IT)) {
            // Classic Wenyan: 吾有一言。曰「「問天地好在。」」。書之。
            if (inits.isEmpty()) {
                out.add(new Stmt.PrintStmt(null, p));
            } else {
                for (Expr init : inits) {
                    out.add(new Stmt.PrintStmt(init, p));
                }
            }
        } else {
            // Anonymous values pushed to implicit register
            if (inits.isEmpty()) {
                throw error(peek(), "變數宣告預期「名之曰」或「書之」");
            }
            for (Expr init : inits) {
                out.add(new Stmt.ExprStmt(init, p));
            }
        }
    }

    private boolean checkAhead(TokenType type) {
        return idx + 1 < tokens.size() && tokens.get(idx + 1).type() == type;
    }

    private Stmt.AssignStmt parseAssignStmt() {
        SourcePos p = expect(TokenType.KW_PAST, "預期「昔之」").pos();
        Expr target = parsePostfixExpr();
        expect(TokenType.KW_ZHE, "賦值目標後預期「者」");
        expect(TokenType.KW_NOW, "賦值語句預期「今」");
        Expr value = parseExpr();
        expect(TokenType.KW_ASSIGN_END, "賦值語句結尾預期「是矣」");
        return new Stmt.AssignStmt(target, value, p);
    }

    private Stmt.IfStmt parseIfStmt() {
        SourcePos p = expect(TokenType.KW_IF, "預期「若」").pos();
        List<Stmt.IfBranch> branches = new ArrayList<>();

        Expr cond = parseExpr();
        expect(TokenType.KW_ZHE, "條件後預期「者」");
        List<Stmt> body = parseBlockUntil(TokenType.KW_ELIF, TokenType.KW_ELSE, TokenType.KW_END_BLOCK);
        branches.add(new Stmt.IfBranch(cond, body, p));

        while (match(TokenType.KW_ELIF)) {
            SourcePos bp = previous().pos();
            Expr eCond = parseExpr();
            expect(TokenType.KW_ZHE, "「或若」條件後預期「者」");
            List<Stmt> eBody = parseBlockUntil(TokenType.KW_ELIF, TokenType.KW_ELSE, TokenType.KW_END_BLOCK);
            branches.add(new Stmt.IfBranch(eCond, eBody, bp));
        }

        List<Stmt> elseBody = List.of();
        if (match(TokenType.KW_ELSE)) {
            elseBody = parseBlockUntil(TokenType.KW_END_BLOCK);
        }
        expect(TokenType.KW_END_BLOCK, "條件區塊結尾預期「云云」");
        return new Stmt.IfStmt(branches, elseBody, p);
    }

    private Stmt.WhileStmt parseWhileStmt() {
        SourcePos p = expect(TokenType.KW_WHILE, "預期「當」").pos();
        Expr cond = parseExpr();
        expect(TokenType.KW_WHILE_END, "「當」條件後預期「之時」");
        List<Stmt> body = parseBlockUntil(TokenType.KW_END_BLOCK);
        expect(TokenType.KW_END_BLOCK, "迴圈結尾預期「云云」");
        return new Stmt.WhileStmt(cond, body, p);
    }

    private Stmt.WhileStmt parseLoopForeverStmt() {
        SourcePos p = expect(TokenType.KW_LOOP_FOREVER, "預期「恆為是」").pos();
        List<Stmt> body = parseBlockUntil(TokenType.KW_END_BLOCK);
        expect(TokenType.KW_END_BLOCK, "「恆為是」結尾預期「云云」");
        return new Stmt.WhileStmt(new Expr.BoolLit(true, p), body, p);
    }

    private Stmt.RepeatStmt parseRepeatStmt() {
        SourcePos p = expect(TokenType.KW_REPEAT, "預期「為是」").pos();
        Expr count = parseExpr();
        expect(TokenType.KW_TIMES, "「為是」次數後預期「遍」");
        List<Stmt> body = parseBlockUntil(TokenType.KW_END_BLOCK);
        expect(TokenType.KW_END_BLOCK, "「為是...遍」結尾預期「云云」");
        return new Stmt.RepeatStmt(count, body, p);
    }

    private Stmt.ForRangeStmt parseForRangeStmt() {
        SourcePos p = expect(TokenType.KW_FOR_FROM, "預期「自」").pos();
        Expr start = parseExpr();
        expect(TokenType.KW_FOR_TO, "「自」後預期「至」");
        Expr end = parseExpr();
        expect(TokenType.KW_BY, "「至」後預期「以」以指定計數變數");
        String varName = expectName("計數變數名");
        List<Stmt> body = parseBlockUntil(TokenType.KW_END_BLOCK);
        expect(TokenType.KW_END_BLOCK, "計數迴圈結尾預期「云云」");
        return new Stmt.ForRangeStmt(varName, start, end, body, p);
    }

    private Stmt.ForEachStmt parseForEachStmt() {
        SourcePos p = expect(TokenType.KW_FOREACH, "預期「凡」").pos();
        Expr iterable = parseExpr();
        expect(TokenType.KW_IN, "「凡」後預期「中之」");

        TypeRef elemType = null;
        String varName;
        // Support both: 凡「列」中之「元」 (inferred) and 凡「列」中之言「元」 / 凡「列」中之「圓」「元」 (explicit type)
        if (check(TokenType.TYPE_NAME)) {
            elemType = parseTypeRef();
            varName = expectName("迭代變數名");
        } else if (check(TokenType.IDENT)) {
            int saved = idx;
            TypeRef maybeType = parseTypeRef();
            if (check(TokenType.IDENT)) {
                elemType = maybeType;
                varName = advance().text();
            } else {
                idx = saved;
                varName = expectName("迭代變數名");
            }
        } else {
            throw error(peek(), "「中之」後預期元素變數名或型別");
        }

        List<Stmt> body = parseBlockUntil(TokenType.KW_END_BLOCK);
        expect(TokenType.KW_END_BLOCK, "遍歷迴圈結尾預期「云云」");
        return new Stmt.ForEachStmt(elemType, varName, iterable, body, p);
    }

    private Stmt.SwitchStmt parseSwitchStmt() {
        SourcePos p = expect(TokenType.KW_SWITCH, "預期「察」").pos();
        Expr selector = parseExpr();
        expect(TokenType.KW_SWITCH_END, "「察」表達式後預期「之象」");

        List<Stmt.SwitchCase> cases = new ArrayList<>();
        List<Stmt> defaultBody = List.of();

        while (!isAtEnd() && !check(TokenType.KW_END_BLOCK)) {
            skipCommas();
            if (check(TokenType.KW_CASE)) {
                SourcePos cp = advance().pos();
                Expr label = parseExpr();
                expect(TokenType.KW_ZHE, "「若為」條件後預期「者」");
                List<Stmt> cBody = parseBlockUntil(TokenType.KW_CASE, TokenType.KW_DEFAULT, TokenType.KW_END_BLOCK);
                cases.add(new Stmt.SwitchCase(label, cBody, cp));
            } else if (check(TokenType.KW_DEFAULT)) {
                advance();
                defaultBody = parseBlockUntil(TokenType.KW_END_BLOCK);
            } else {
                throw error(peek(), "「察...之象」中預期「若為」、「若餘者」或「云云」");
            }
        }
        expect(TokenType.KW_END_BLOCK, "「察...之象」結尾預期「云云」");
        return new Stmt.SwitchStmt(selector, cases, defaultBody, p);
    }

    private Stmt.TryStmt parseTryStmt() {
        SourcePos p = expect(TokenType.KW_TRY, "預期「試」").pos();
        List<Stmt> tryBody = parseBlockUntil(TokenType.KW_CATCH, TokenType.KW_FINALLY, TokenType.KW_END_BLOCK);

        List<Stmt.CatchClause> catches = new ArrayList<>();
        while (match(TokenType.KW_CATCH)) {
            SourcePos cp = previous().pos();
            TypeRef excType = parseTypeRef();
            match(TokenType.KW_SAY); // optional 曰
            String varName = expectName("異常變數名");
            List<Stmt> cBody = parseBlockUntil(TokenType.KW_CATCH, TokenType.KW_FINALLY, TokenType.KW_END_BLOCK);
            catches.add(new Stmt.CatchClause(excType, varName, cBody, cp));
        }

        List<Stmt> finallyBody = List.of();
        if (match(TokenType.KW_FINALLY)) {
            finallyBody = parseBlockUntil(TokenType.KW_END_BLOCK);
        }

        expect(TokenType.KW_END_BLOCK, "「試...捕」結尾預期「云云」");
        return new Stmt.TryStmt(tryBody, catches, finallyBody, p);
    }

    // ==================== Expressions ====================

    public Expr parseExpr() {
        return parseOr();
    }

    private Expr parseOr() {
        Expr left = parseAnd();
        while (match(TokenType.KW_OR)) {
            SourcePos p = previous().pos();
            Expr right = parseAnd();
            left = new Expr.BinaryExpr(Expr.BinaryOp.OR, left, right, p);
        }
        return left;
    }

    private Expr parseAnd() {
        Expr left = parseComparison();
        while (match(TokenType.KW_AND)) {
            SourcePos p = previous().pos();
            Expr right = parseComparison();
            left = new Expr.BinaryExpr(Expr.BinaryOp.AND, left, right, p);
        }
        return left;
    }

    private Expr parseComparison() {
        Expr left = parseArithmetic();
        if (match(TokenType.KW_INSTANCEOF)) {
            SourcePos p = previous().pos();
            TypeRef type = parseTypeRef();
            return new Expr.InstanceOfExpr(left, type, p);
        }
        Expr.BinaryOp op = switch (peek().type()) {
            case KW_GT -> Expr.BinaryOp.GT;
            case KW_LT -> Expr.BinaryOp.LT;
            case KW_LE -> Expr.BinaryOp.LE;
            case KW_GE -> Expr.BinaryOp.GE;
            case KW_EQ -> Expr.BinaryOp.EQ;
            case KW_NEQ -> Expr.BinaryOp.NEQ;
            default -> null;
        };
        if (op != null) {
            SourcePos p = advance().pos();
            Expr right = parseArithmetic();
            return new Expr.BinaryExpr(op, left, right, p);
        }
        return left;
    }

    private Expr parseArithmetic() {
        TokenType t = peek().type();
        if (t == TokenType.KW_ADD || t == TokenType.KW_SUB || t == TokenType.KW_MUL
                || t == TokenType.KW_DIV || t == TokenType.KW_MOD) {
            SourcePos p = advance().pos();
            Expr.BinaryOp op = switch (t) {
                case KW_ADD -> Expr.BinaryOp.ADD;
                case KW_SUB -> Expr.BinaryOp.SUB;
                case KW_MUL -> Expr.BinaryOp.MUL;
                case KW_DIV -> Expr.BinaryOp.DIV;
                case KW_MOD -> Expr.BinaryOp.MOD;
                default -> throw new IllegalStateException();
            };
            Expr left = parseArithmetic();
            expect(TokenType.KW_BY, "算術運算「" + op + "」後預期「以」");
            Expr right = parseArithmetic();
            if (op == Expr.BinaryOp.DIV && match(TokenType.KW_MOD_SUFFIX)) {
                op = Expr.BinaryOp.MOD;
            }
            return new Expr.BinaryExpr(op, left, right, p);
        }
        return parseUnary();
    }

    private Expr parseUnary() {
        if (match(TokenType.KW_NEG)) {
            SourcePos p = previous().pos();
            return new Expr.UnaryExpr(Expr.UnaryOp.NEG, parseUnary(), p);
        }
        if (match(TokenType.KW_NOT)) {
            SourcePos p = previous().pos();
            return new Expr.UnaryExpr(Expr.UnaryOp.NOT, parseUnary(), p);
        }
        if (match(TokenType.KW_CAST)) {
            SourcePos p = previous().pos();
            Expr expr = parseUnary();
            expect(TokenType.KW_AS, "型別轉換「化」後預期「為」");
            TypeRef targetType = parseTypeRef();
            return new Expr.CastExpr(expr, targetType, p);
        }
        return parseCallOrPostfix();
    }

    private Expr parseCallOrPostfix() {
        if (check(TokenType.KW_APPLY) || check(TokenType.KW_CALL)) {
            SourcePos p = advance().pos();
            Expr target = parsePostfixExpr();
            List<Expr> args = new ArrayList<>();
            while (match(TokenType.KW_ARG)) {
                args.add(parseExpr());
            }

            Expr call;
            if (target instanceof Expr.VarRef vr) {
                call = new Expr.CallExpr(null, vr.name(), args, p);
            } else if (target instanceof Expr.MemberAccess ma) {
                call = new Expr.CallExpr(ma.target(), ma.memberName(), args, p);
            } else {
                throw error(peek(), "「施」/「呼」後須為術名或「物件之方法」");
            }
            return parsePostfixTail(call);
        }
        return parsePostfixExpr();
    }

    private Expr parsePostfixExpr() {
        Expr expr = parsePrimary();
        return parsePostfixTail(expr);
    }

    private Expr parsePostfixTail(Expr expr) {
        while (true) {
            if (match(TokenType.KW_DOT)) {
                SourcePos p = previous().pos();
                String member = expectName("成員名");
                expr = new Expr.MemberAccess(expr, member, p);
            } else if (match(TokenType.KW_INDEX)) {
                SourcePos p = previous().pos();
                Expr index = parsePrimary();
                expr = new Expr.ArrayIndex(expr, index, p);
            } else if (match(TokenType.KW_ARRAY_LEN)) {
                SourcePos p = previous().pos();
                expr = new Expr.ArrayLength(expr, p);
            } else {
                break;
            }
        }
        return expr;
    }

    private Expr parsePrimary() {
        Token t = peek();
        SourcePos p = t.pos();
        return switch (t.type()) {
            case INT_LIT -> {
                advance();
                yield new Expr.IntLit((Integer) t.literalValue(), p);
            }
            case LONG_LIT -> {
                advance();
                yield new Expr.LongLit((Long) t.literalValue(), p);
            }
            case DOUBLE_LIT -> {
                advance();
                yield new Expr.DoubleLit((Double) t.literalValue(), p);
            }
            case FLOAT_LIT -> {
                advance();
                yield new Expr.FloatLit((Float) t.literalValue(), p);
            }
            case BOOL_LIT -> {
                advance();
                yield new Expr.BoolLit((Boolean) t.literalValue(), p);
            }
            case CHAR -> {
                advance();
                yield new Expr.CharLit((Character) t.literalValue(), p);
            }
            case STRING -> {
                advance();
                yield new Expr.StringLit((String) t.literalValue(), p);
            }
            case NULL_LIT -> {
                advance();
                yield new Expr.NullLit(p);
            }
            case KW_THIS -> {
                advance();
                yield new Expr.ThisExpr(p);
            }
            case KW_SUPER -> {
                advance();
                yield new Expr.SuperExpr(p);
            }
            case KW_IT -> {
                advance();
                yield new Expr.ItExpr(p);
            }
            case IDENT, TYPE_NAME -> {
                advance();
                yield new Expr.VarRef(t.text(), p);
            }
            case LPAREN -> {
                advance();
                Expr inner = parseExpr();
                expect(TokenType.RPAREN, "括號未閉合，預期「）」");
                yield inner;
            }
            case KW_NEW -> {
                advance();
                TypeRef type = parseTypeRef();
                List<Expr> args = new ArrayList<>();
                while (match(TokenType.KW_ARG)) {
                    args.add(parseExpr());
                }
                yield new Expr.NewExpr(type, args, p);
            }
            case KW_NEW_ARRAY -> {
                advance();
                expect(TokenType.LGEN, "「新造陣」後預期「【」");
                TypeRef elemType = parseTypeRef();
                expect(TokenType.RGEN, "「新造陣」元素型別預期「】」閉合");
                if (match(TokenType.KW_LENGTH_KW)) {
                    Expr len = parseUnary();
                    yield new Expr.NewArrayExpr(elemType, len, List.of(), p);
                } else if (match(TokenType.KW_SAY)) {
                    List<Expr> elems = new ArrayList<>();
                    elems.add(parseUnary());
                    while (match(TokenType.COMMA) || match(TokenType.KW_SAY)) {
                        elems.add(parseUnary());
                    }
                    yield new Expr.NewArrayExpr(elemType, null, elems, p);
                } else {
                    throw error(peek(), "「新造陣【型】」後預期「長 <長度>」或「曰 <諸元>」");
                }
            }
            case KW_LAMBDA -> {
                advance();
                List<String> params = new ArrayList<>();
                while (check(TokenType.IDENT)) {
                    params.add(advance().text());
                    match(TokenType.COMMA);
                }
                if (match(TokenType.KW_IMPLEMENTS)) { // 行 <expr>
                    Expr bodyExpr = parseExpr();
                    yield new Expr.LambdaExpr(params, bodyExpr, List.of(), p);
                } else if (match(TokenType.KW_SAY)) { // 曰 <stmts> 云云
                    List<Stmt> bodyStmts = parseBlockUntil(TokenType.KW_END_BLOCK);
                    expect(TokenType.KW_END_BLOCK, "匿名術區塊結尾預期「云云」");
                    yield new Expr.LambdaExpr(params, null, bodyStmts, p);
                } else {
                    throw error(peek(), "「匿術」後預期「行 <表達式>」或「曰 <語句列> 云云」");
                }
            }
            default -> throw error(t, "預期表達式，但遇到「" + t.text() + "」(" + t.type() + ")");
        };
    }

    // ==================== Helpers ====================

    private void skipCommas() {
        while (check(TokenType.COMMA)) {
            advance();
        }
    }

    private String expectName(String role) {
        if (check(TokenType.IDENT) || check(TokenType.TYPE_NAME)) {
            return advance().text();
        }
        throw error(peek(), "預期" + role + "（請以「...」括之），但遇到「" + peek().text() + "」");
    }

    private Token expect(TokenType type, String msg) {
        if (check(type)) {
            return advance();
        }
        throw error(peek(), msg + "（實際遇到：「" + peek().text() + "」）");
    }

    private boolean match(TokenType type) {
        if (check(type)) {
            advance();
            return true;
        }
        return false;
    }

    private boolean check(TokenType type) {
        return !isAtEnd() && peek().type() == type;
    }

    private boolean checkAny(TokenType... types) {
        if (isAtEnd()) return false;
        TokenType cur = peek().type();
        for (TokenType t : types) {
            if (cur == t) return true;
        }
        return false;
    }

    private boolean isAtEnd() {
        return peek().type() == TokenType.EOF;
    }

    private Token peek() {
        return tokens.get(idx);
    }

    private Token previous() {
        return tokens.get(idx - 1);
    }

    private Token advance() {
        if (!isAtEnd()) idx++;
        return previous();
    }

    private CompileException error(Token tok, String msg) {
        return new CompileException(new Diagnostic(Diagnostic.Severity.ERROR, tok.pos(), msg));
    }
}
