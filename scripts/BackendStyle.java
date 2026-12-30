import com.sun.source.tree.AnnotationTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.IfTree;
import com.sun.source.tree.LiteralTree;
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
import java.util.TreeMap;
import java.util.regex.Pattern;

class BackendStyle extends TreeScanner<Void, Void> {
	private static final int INLINE_LIMIT = 3;

	private final CompilationUnitTree unit;
	private final SourcePositions positions;
	private final String source;
	private final TreeMap<Integer, String> insertions = new TreeMap<>(Comparator.reverseOrder());
	private final String newline;
	private final List<Integer> unbraced = new ArrayList<>();
	private final List<String> violations = new ArrayList<>();

	private BackendStyle(CompilationUnitTree unit, SourcePositions positions) throws IOException {
		this.unit = unit;
		this.positions = positions;
		this.source = unit.getSourceFile().getCharContent(false).toString();
		this.newline = source.contains("\r\n") ? "\r\n" : "\n";
	}

	private void lineBreak(int offset) {
		insertions.put(offset, newline);
	}

	private void problem(int position, String message) {
		violations.add(unit.getSourceFile().getName() + ":" + unit.getLineMap().getLineNumber(position) + ": " + message);
	}

	@Override
	public Void visitIf(IfTree node, Void unused) {
		if (node.getThenStatement().getKind() != Tree.Kind.BLOCK) {
			int condition = (int) positions.getEndPosition(unit, node.getCondition());
			int end = (int) positions.getEndPosition(unit, node.getThenStatement());

			insertions.put(condition, " {");
			insertions.merge(end, newline + "}", String::concat);
			unbraced.add(condition);
		}

		return super.visitIf(node, unused);
	}

	@Override
	public Void visitLiteral(LiteralTree node, Void unused) {
		if (node.getValue() instanceof String value) {
			String error = SqlLayout.violation(value);

			if (error != null) {
				problem((int) positions.getStartPosition(unit, node), error);
			}
		}

		return super.visitLiteral(node, unused);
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
				lineBreak(start);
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
			lineBreak(closing);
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
		// Work backward so each offset still refers to the original syntax tree.
		insertions.forEach((offset, text) -> {
			int from = offset;
			while (from > 0 && (source.charAt(from - 1) == ' ' || source.charAt(from - 1) == '\t')) {
				from--;
			}
			output.replace(from, offset, text);
		});

		Files.writeString(path, output);
	}

	private static List<Path> sources(String pattern) throws IOException {
		var paths = new ArrayList<Path>();

		for (String module : List.of("apis", "application", "shared")) {
			try (var files = Files.walk(Path.of(module))) {
				files.filter(path -> path.toString().replace('\\', '/').matches(pattern))
					.forEach(paths::add);
			}
		}

		return paths;
	}

	public static void main(String[] args) throws IOException {
		boolean check = args.length == 1 && args[0].equals("--check");

		if (args.length != 0 && !check) {
			throw new IllegalArgumentException("Usage: java scripts/BackendStyle.java [--check]");
		}

		var compiler = ToolProvider.getSystemJavaCompiler();
		var diagnostics = new DiagnosticCollector<JavaFileObject>();
		var paths = sources(".+/src/(main|test)/java/.+[.]java");
		int changed = 0;
		boolean invalid = false;
		var sqlFiles = sources(".+/src/(main|test)/.+[.]sql");

		for (Path path : sqlFiles) {
			String error = SqlLayout.violation(Files.readString(path));

			if (error != null) {
				System.err.println(path + ": " + error);
				invalid = true;
			}
		}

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
				var scanner = new BackendStyle(unit, positions);
				scanner.scan(unit, null);

				if (!scanner.insertions.isEmpty()) {
					changed++;

					if (check) {
						for (var edit : scanner.insertions.entrySet()) {
							if (edit.getValue().equals(scanner.newline)) {
								scanner.problem(edit.getKey(), "Use one argument per line for lists longer than three");
								break;
							}
						}
					} else {
						scanner.write(Path.of(unit.getSourceFile().toUri()));
					}
				}

				if (check) {
					scanner.unbraced.forEach(offset -> scanner.problem(offset, "Use braces for every if body"));
				}

				scanner.violations.forEach(System.err::println);
				invalid |= !scanner.violations.isEmpty();
			}
		}

		System.out.println("Java files: " + paths.size() + ", SQL files: " + sqlFiles.size() + ", Java edits: " + changed);

		if (invalid || (check && changed > 0)) {
			System.exit(1);
		}
	}
}

// Inspect DML in Java strings and SQL resources without rewriting Flyway history.
final class SqlLayout {
	private static final Pattern STATEMENT = Pattern.compile(
		"(?is)^\\s*(?:SELECT\\b|INSERT\\s+INTO\\b|DELETE\\s+FROM\\b|UPDATE\\s+\\S+\\s+.*?\\bSET\\b|WITH\\s+\\S+\\s+AS\\b)"
	);

	private static final Pattern QUOTED = Pattern.compile(
		"(?s)'(?:''|[^'])*+'|\"(?:\"\"|[^\"])*\"|--[^\\r\\n]*|/\\*.*?\\*/|\\$(\\w*)\\$.*?\\$\\1\\$"
	);

	private static final Pattern CLAUSE = Pattern.compile(
		"(?i)(?<![.:\\w])(?:DELETE FROM|INSERT INTO|FOR UPDATE|ON CONFLICT|DO UPDATE|DO NOTHING|"
			+ "(?:(?:INNER|LEFT|RIGHT|FULL|CROSS)(?: OUTER)? )?JOIN|ORDER BY|GROUP BY|UNION(?: ALL)?|"
			+ "WITH|SELECT|FROM|WHERE|HAVING|LIMIT|OFFSET|RETURNING|SET|UPDATE|VALUES|ON)\\b"
	);

	private SqlLayout() {
	}

	static String violation(String sql) {
		String visible = QUOTED.matcher(sql).replaceAll(" ");

		for (String statement : visible.split(";")) {
			String error = checkStatement(statement);

			if (error != null) {
				return error;
			}
		}

		return null;
	}

	private static String checkStatement(String visible) {
		if (!STATEMENT.matcher(visible).find()) {
			return null;
		}

		for (String line : visible.lines().toList()) {
			var clauses = CLAUSE.matcher(line);

			while (clauses.find()) {
				String keyword = clauses.group();

				if (!keyword.equals(keyword.toUpperCase(java.util.Locale.ROOT))) {
					return "Uppercase SQL clause: " + keyword;
				}

				if (!line.substring(0, clauses.start()).isBlank()) {
					return "Start SQL clause on its own line: " + keyword;
				}
			}
		}

		return null;
	}
}
