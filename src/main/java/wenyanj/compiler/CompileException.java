package wenyanj.compiler;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 編譯期異常，封裝一或多條診斷訊息。
 */
public class CompileException extends RuntimeException {
    private final List<Diagnostic> diagnostics;

    public CompileException(Diagnostic diagnostic) {
        this(List.of(diagnostic));
    }

    public CompileException(List<Diagnostic> diagnostics) {
        super(diagnostics.stream().map(Diagnostic::toString).collect(Collectors.joining("\n")));
        this.diagnostics = List.copyOf(diagnostics);
    }

    public List<Diagnostic> getDiagnostics() {
        return diagnostics;
    }
}
