import com.sun.source.util.JavacTask;
import javax.tools.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

// Syntax-only check for a dependency-free machine. Run as java CheckSyntax.java <backend>.
public class CheckSyntax {
    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]).resolve("src/main/java");
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        try (var files = Files.walk(root);
             var manager = compiler.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8)) {
            var sources = files.filter(f -> f.toString().endsWith(".java")).toList();
            if (sources.isEmpty()) throw new IllegalArgumentException("No Java files in " + root);
            JavacTask task = (JavacTask)compiler.getTask(null, manager, diagnostics,
                List.of("-proc:none", "--release", "17"), null, manager.getJavaFileObjectsFromPaths(sources));
            task.parse();
            int errors = 0;
            for (var d : diagnostics.getDiagnostics()) {
                if (d.getKind() == Diagnostic.Kind.ERROR) {
                    errors++;
                    System.err.println(d);
                }
            }
            System.out.println(sources.size() + " Java files parsed, syntax errors: " + errors);
            if (errors != 0) System.exit(1);
        }
    }
}
