import com.sun.source.tree.AnnotationTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.NewClassTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreeScanner;
import com.sun.source.util.Trees;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaFileObject;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

class VerticalArguments extends TreeScanner<Void, Void> {
	private static final int INLINE_LIMIT = 3;

	private final CompilationUnitTree unit;
	private final SourcePositions positions;
	private final String source;
	private final TreeSet<Integer> breaks = new TreeSet<>(Comparator.reverseOrder());

	private VerticalArguments(CompilationUnitTree unit, SourcePositions positions) throws IOException {
		this.unit = unit;
		this.positions = positions;
		this.source = unit.getSourceFile().getCharContent(false).toString();
	}

	private void separate(List<? extends Tree> items) {
		if (items.size() <= INLINE_LIMIT) {
			return;
		}

		for (var item : items) {
			int start = (int) positions.getStartPosition(unit, item);
			int previous = start - 1;

			while (previous >= 0 && Character.isWhitespace(source.charAt(previous))) {
				previous--;
			}

			if (previous >= 0 && !source.substring(previous + 1, start).contains("\n")) {
				breaks.add(start);
			}
		}

		int end = (int) positions.getEndPosition(unit, items.getLast());
		if (end < 0) {
			return;
		}

		int closing = end;
		while (closing < source.length() && Character.isWhitespace(source.charAt(closing))) {
			closing++;
		}

		if (source.startsWith(")", closing) && !source.substring(end, closing).contains("\n")) {
			breaks.add(closing);
		}
	}

	@Override
	public Void visitMethodInvocation(MethodInvocationTree node, Void unused) {
		separate(node.getArguments());
		return super.visitMethodInvocation(node, unused);
	}

	@Override
	public Void visitNewClass(NewClassTree node, Void unused) {
		separate(node.getArguments());
		return super.visitNewClass(node, unused);
	}

	@Override
	public Void visitMethod(MethodTree node, Void unused) {
		separate(node.getParameters());
		return super.visitMethod(node, unused);
	}

	@Override
	public Void visitLambdaExpression(LambdaExpressionTree node, Void unused) {
		separate(node.getParameters());
		return super.visitLambdaExpression(node, unused);
	}

	@Override
	public Void visitAnnotation(AnnotationTree node, Void unused) {
		separate(node.getArguments());
		return super.visitAnnotation(node, unused);
	}

	private void write(Path path) throws IOException {
		var output = new StringBuilder(source);
		var newline = source.contains("\r\n") ? "\r\n" : "\n";

		// Work backward so each offset still refers to the original syntax tree.
		for (var offset : breaks) {
			int from = offset;
			while (from > 0 && (source.charAt(from - 1) == ' ' || source.charAt(from - 1) == '\t')) {
				from--;
			}
			output.replace(from, offset, newline);
		}

		Files.writeString(path, output);
	}

	private static List<Path> sources() throws IOException {
		var paths = new ArrayList<Path>();

		for (String module : List.of("apis", "application", "shared")) {
			try (var files = Files.walk(Path.of(module))) {
				files.filter(path -> path.toString().replace('\\', '/').matches(".+/src/(main|test)/java/.+[.]java"))
					.forEach(paths::add);
			}
		}

		return paths;
	}

	public static void main(String[] args) throws IOException {
		boolean check = args.length == 1 && args[0].equals("--check");

		if (args.length != 0 && !check) {
			throw new IllegalArgumentException("Usage: java scripts/VerticalArguments.java [--check]");
		}

		var compiler = ToolProvider.getSystemJavaCompiler();
		var diagnostics = new DiagnosticCollector<JavaFileObject>();
		var paths = sources();
		int changed = 0;

		try (var manager = compiler.getStandardFileManager(null, null, StandardCharsets.UTF_8)) {
			var task = (JavacTask) compiler.getTask(
				null,
				manager,
				diagnostics,
				List.of("-proc:none"),
				null,
				manager.getJavaFileObjectsFromPaths(paths)
			);
			var positions = Trees.instance(task).getSourcePositions();
			var units = task.parse();

			for (var diagnostic : diagnostics.getDiagnostics()) {
				if (diagnostic.getKind() == Diagnostic.Kind.ERROR) {
					throw new IOException(diagnostic.toString());
				}
			}

			for (var unit : units) {
				var scanner = new VerticalArguments(unit, positions);
				scanner.scan(unit, null);

				if (scanner.breaks.isEmpty()) {
					continue;
				}

				var path = Path.of(unit.getSourceFile().toUri());
				changed++;

				if (check) {
					System.err.println("Expected vertical arguments in " + path);
				} else {
					scanner.write(path);
				}
			}
		}

		System.out.println("Files scanned: " + paths.size() + ", requiring vertical arguments: " + changed);

		if (check && changed > 0) {
			System.exit(1);
		}
	}
}
