package wenyanj.compiler.ast;

import wenyanj.compiler.SourcePos;

import java.util.List;
import java.util.Set;

/**
 * 頂層與成員宣告 AST 節點。
 */
public final class Decl {
    private Decl() {}

    public record ImportDecl(String target, SourcePos pos) {}

    public record TypeParamDecl(String name, List<TypeRef> bounds, SourcePos pos) {}

    public record ParamDecl(TypeRef type, String name, SourcePos pos) {}

    public record FieldDecl(
            Set<Modifier> modifiers,
            TypeRef type,
            String name,
            Expr initializer,
            SourcePos pos
    ) {}

    public record ConstructorDecl(
            Set<Modifier> modifiers,
            String className,
            List<ParamDecl> params,
            List<TypeRef> throwsTypes,
            List<Stmt> body,
            SourcePos pos
    ) {}

    public record MethodDecl(
            Set<Modifier> modifiers,
            List<TypeParamDecl> typeParams,
            String name,
            List<ParamDecl> params,
            TypeRef returnType,
            List<TypeRef> throwsTypes,
            List<Stmt> body,
            boolean isAbstractOrInterfaceSig,
            SourcePos pos
    ) {}

    public sealed interface TypeDecl permits ClassDecl, InterfaceDecl, EnumDecl {
        Set<Modifier> modifiers();
        String name();
        SourcePos pos();
    }

    public record ClassDecl(
            Set<Modifier> modifiers,
            String name,
            List<TypeParamDecl> typeParams,
            TypeRef superClass,
            List<TypeRef> interfaces,
            List<FieldDecl> fields,
            List<ConstructorDecl> constructors,
            List<MethodDecl> methods,
            SourcePos pos
    ) implements TypeDecl {}

    public record InterfaceDecl(
            Set<Modifier> modifiers,
            String name,
            List<TypeParamDecl> typeParams,
            List<TypeRef> superInterfaces,
            List<MethodDecl> methods,
            SourcePos pos
    ) implements TypeDecl {}

    public record EnumDecl(
            Set<Modifier> modifiers,
            String name,
            List<String> constants,
            SourcePos pos
    ) implements TypeDecl {}

    public record CompilationUnit(
            String packageName,
            List<ImportDecl> imports,
            List<TypeDecl> typeDecls,
            List<MethodDecl> topLevelFunctions,
            List<Stmt> topLevelStmts,
            SourcePos pos
    ) {}
}
