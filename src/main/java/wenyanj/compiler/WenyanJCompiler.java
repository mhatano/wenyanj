package wenyanj.compiler;

import wenyanj.compiler.ast.Decl;
import wenyanj.compiler.codegen.JavaCodeGenerator;
import wenyanj.compiler.codegen.JvmCompiler;
import wenyanj.compiler.lexer.Lexer;
import wenyanj.compiler.lexer.Token;
import wenyanj.compiler.parser.Parser;
import wenyanj.compiler.types.CheckedProgram;
import wenyanj.compiler.types.TypeChecker;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * 文言J 編譯管線總控（詞法 -> 語法 -> 靜態型別檢查 -> Java 轉譯 -> JVM 位元組碼編譯）。
 */
public final class WenyanJCompiler {
    public record CompileResult(
            String mainClassName,
            Map<String, String> javaSources,
            List<Path> writtenJavaFiles,
            Path classOutputDir
    ) {}

    public CheckedProgram check(String fileName, String source) {
        List<Token> tokens = new Lexer(fileName, source).tokenize();
        Decl.CompilationUnit unit = new Parser(tokens).parseCompilationUnit();
        return new TypeChecker(unit).check();
    }

    public CompileResult transpile(String fileName, String source, String mainClassName) {
        CheckedProgram checked = check(fileName, source);
        JavaCodeGenerator gen = new JavaCodeGenerator(checked, mainClassName);
        Map<String, String> javaSources = gen.generate();
        return new CompileResult(gen.getMainClassQualifiedName(), javaSources, List.of(), null);
    }

    public CompileResult compile(
            String fileName,
            String source,
            String mainClassName,
            Path javaOutDir,
            Path classOutDir
    ) throws IOException {
        CheckedProgram checked = check(fileName, source);
        JavaCodeGenerator gen = new JavaCodeGenerator(checked, mainClassName);
        Map<String, String> javaSources = gen.generate();
        List<Path> written = JvmCompiler.compileToBytecode(javaSources, javaOutDir, classOutDir, null);
        return new CompileResult(gen.getMainClassQualifiedName(), javaSources, written, classOutDir);
    }

    public CompileResult compileFile(Path sourceFile, Path javaOutDir, Path classOutDir) throws IOException {
        String source = Files.readString(sourceFile, StandardCharsets.UTF_8);
        String fileName = sourceFile.getFileName().toString();
        String stem = fileName.contains(".") ? fileName.substring(0, fileName.lastIndexOf('.')) : fileName;
        return compile(fileName, source, stem, javaOutDir, classOutDir);
    }
}
