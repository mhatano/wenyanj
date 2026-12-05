package wenyanj.cli;

import wenyanj.compiler.CompileException;
import wenyanj.compiler.Diagnostic;
import wenyanj.compiler.WenyanJCompiler;
import wenyanj.compiler.codegen.JvmCompiler;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 文言J 命令列介面（CLI）。
 *
 * 用法：
 *   wenyanj check     <source.wyj>
 *   wenyanj transpile <source.wyj> [-o <java-dir>]
 *   wenyanj compile   <source.wyj> [--java-out <dir>] [--class-out <dir>]
 *   wenyanj run       <source.wyj> [--java-out <dir>] [--class-out <dir>] [-- <args...>]
 */
public final class WenyanJMain {
    public static void main(String[] args) {
        if (args.length < 2) {
            printUsage();
            System.exit(1);
        }

        String command = args[0];
        Path sourceFile = Path.of(args[1]);
        Path javaOut = Path.of("build/java");
        Path classOut = Path.of("build/classes");
        boolean explicitJavaOut = false;
        List<String> programArgs = new ArrayList<>();

        for (int i = 2; i < args.length; i++) {
            switch (args[i]) {
                case "-o", "--java-out" -> {
                    if (i + 1 < args.length) {
                        javaOut = Path.of(args[++i]);
                        explicitJavaOut = true;
                    }
                }
                case "-d", "--class-out" -> {
                    if (i + 1 < args.length) {
                        classOut = Path.of(args[++i]);
                    }
                }
                case "--" -> {
                    for (int j = i + 1; j < args.length; j++) {
                        programArgs.add(args[j]);
                    }
                    i = args.length;
                }
                default -> programArgs.add(args[i]);
            }
        }

        if (!Files.exists(sourceFile)) {
            System.err.println("找不到檔案：" + sourceFile.toAbsolutePath());
            System.exit(1);
        }

        WenyanJCompiler compiler = new WenyanJCompiler();
        try {
            switch (command) {
                case "check" -> {
                    String src = Files.readString(sourceFile, StandardCharsets.UTF_8);
                    compiler.check(sourceFile.getFileName().toString(), src);
                    System.out.println("型別檢查通過：" + sourceFile);
                }
                case "transpile" -> {
                    String src = Files.readString(sourceFile, StandardCharsets.UTF_8);
                    String fileName = sourceFile.getFileName().toString();
                    String stem = fileName.contains(".") ? fileName.substring(0, fileName.lastIndexOf('.')) : fileName;
                    WenyanJCompiler.CompileResult res = compiler.transpile(fileName, src, stem);
                    if (explicitJavaOut) {
                        Files.createDirectories(javaOut);
                        for (Map.Entry<String, String> e : res.javaSources().entrySet()) {
                            Path p = javaOut.resolve(e.getKey());
                            if (p.getParent() != null) Files.createDirectories(p.getParent());
                            Files.writeString(p, e.getValue(), StandardCharsets.UTF_8);
                            System.out.println("已輸出中間 Java 檔案：" + p.toAbsolutePath());
                        }
                    } else {
                        for (Map.Entry<String, String> e : res.javaSources().entrySet()) {
                            System.out.println("=== " + e.getKey() + " ===");
                            System.out.println(e.getValue());
                        }
                    }
                }
                case "compile", "build" -> {
                    WenyanJCompiler.CompileResult res = compiler.compileFile(sourceFile, javaOut, classOut);
                    System.out.println("已輸出中間 Java 源碼至：" + javaOut.toAbsolutePath());
                    for (Path p : res.writtenJavaFiles()) {
                        System.out.println("  - " + p.toAbsolutePath());
                    }
                    System.out.println("已編譯 JVM 位元組碼 (.class) 至：" + classOut.toAbsolutePath());
                    System.out.println("入口類別：" + res.mainClassName());
                }
                case "run" -> {
                    WenyanJCompiler.CompileResult res = compiler.compileFile(sourceFile, javaOut, classOut);
                    JvmCompiler.runMainClass(classOut, res.mainClassName(), programArgs.toArray(String[]::new));
                }
                default -> {
                    System.err.println("未知命令：" + command);
                    printUsage();
                    System.exit(1);
                }
            }
        } catch (CompileException ce) {
            for (Diagnostic d : ce.getDiagnostics()) {
                System.err.println(d);
            }
            System.exit(2);
        } catch (Exception e) {
            Throwable cause = e instanceof java.lang.reflect.InvocationTargetException ite && ite.getCause() != null
                    ? ite.getCause() : e;
            cause.printStackTrace(System.err);
            System.exit(3);
        }
    }

    private static void printUsage() {
        System.out.println("""
                WenyanJ (文言爪哇) — 強型別文言 JVM 編譯器
                用法：
                  wenyanj check     <source.wyj>
                  wenyanj transpile <source.wyj> [-o <java-out-dir>]
                  wenyanj compile   <source.wyj> [--java-out <dir>] [--class-out <dir>]
                  wenyanj run       <source.wyj> [--java-out <dir>] [--class-out <dir>] [-- <args...>]
                """);
    }
}
