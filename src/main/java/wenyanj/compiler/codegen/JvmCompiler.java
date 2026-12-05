package wenyanj.compiler.codegen;

import wenyanj.compiler.CompileException;
import wenyanj.compiler.Diagnostic;
import wenyanj.compiler.SourcePos;

import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * JVM 位元組碼編譯與執行器：呼叫 JDK 內建 javac 將中間 Java 源碼編譯為 .class 位元組碼。
 */
public final class JvmCompiler {
    private JvmCompiler() {}

    /**
     * 將中間 Java 源碼寫入 javaOutDir，並透過 javac 編譯成 .class 位元組碼至 classOutDir。
     */
    public static List<Path> compileToBytecode(
            Map<String, String> javaFiles,
            Path javaOutDir,
            Path classOutDir,
            String extraClasspath
    ) throws IOException {
        Files.createDirectories(javaOutDir);
        Files.createDirectories(classOutDir);

        List<Path> writtenFiles = new ArrayList<>();
        for (Map.Entry<String, String> entry : javaFiles.entrySet()) {
            Path target = javaOutDir.resolve(entry.getKey());
            if (target.getParent() != null) {
                Files.createDirectories(target.getParent());
            }
            Files.writeString(target, entry.getValue(), StandardCharsets.UTF_8);
            writtenFiles.add(target);
        }

        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            throw new IllegalStateException("找不到系統 javac 編譯器，請確認正使用 JDK（而非 JRE）執行。");
        }

        DiagnosticCollector<JavaFileObject> collector = new DiagnosticCollector<>();
        try (StandardJavaFileManager fm = compiler.getStandardFileManager(collector, Locale.ROOT, StandardCharsets.UTF_8)) {
            Iterable<? extends JavaFileObject> units = fm.getJavaFileObjectsFromPaths(writtenFiles);

            String cp = System.getProperty("java.class.path", "");
            if (extraClasspath != null && !extraClasspath.isBlank()) {
                cp = cp.isBlank() ? extraClasspath : cp + java.io.File.pathSeparator + extraClasspath;
            }

            List<String> options = new ArrayList<>();
            options.add("-encoding");
            options.add("UTF-8");
            options.add("-d");
            options.add(classOutDir.toAbsolutePath().toString());
            if (!cp.isBlank()) {
                options.add("-cp");
                options.add(cp);
            }

            JavaCompiler.CompilationTask task = compiler.getTask(null, fm, collector, options, null, units);
            boolean ok = Boolean.TRUE.equals(task.call());
            if (!ok) {
                List<Diagnostic> diags = new ArrayList<>();
                for (javax.tools.Diagnostic<? extends JavaFileObject> d : collector.getDiagnostics()) {
                    if (d.getKind() == javax.tools.Diagnostic.Kind.ERROR) {
                        String file = d.getSource() != null ? d.getSource().getName() : "<javac>";
                        diags.add(new Diagnostic(
                                Diagnostic.Severity.ERROR,
                                new SourcePos(file, (int) d.getLineNumber(), (int) d.getColumnNumber()),
                                "[javac] " + d.getMessage(Locale.ROOT)
                        ));
                    }
                }
                throw new CompileException(diags);
            }
        }
        return writtenFiles;
    }

    /**
     * 以獨立 URLClassLoader 載入編譯後的 .class 位元組碼並執行其 main 方法。
     */
    public static void runMainClass(Path classOutDir, String mainClassQualifiedName, String[] args) throws Exception {
        URL[] urls = { classOutDir.toAbsolutePath().toUri().toURL() };
        try (URLClassLoader loader = new URLClassLoader(urls, JvmCompiler.class.getClassLoader())) {
            Class<?> clazz = Class.forName(mainClassQualifiedName, true, loader);
            Method mainMethod = clazz.getMethod("main", String[].class);
            mainMethod.invoke(null, (Object) args);
        }
    }
}
