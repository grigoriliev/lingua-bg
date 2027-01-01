package eu.ideya.lingua.bg.audit;

import static java.nio.charset.StandardCharsets.UTF_8;

import eu.ideya.lingua.bg.audit.StressComparison.Direct;
import eu.ideya.lingua.bg.audit.StressComparison.Direction;
import eu.ideya.lingua.bg.audit.StressComparison.Findings;
import eu.ideya.lingua.bg.audit.StressComparison.Format;
import eu.ideya.lingua.bg.audit.StressComparison.Limits;
import eu.ideya.lingua.bg.audit.StressComparison.Mapping;
import eu.ideya.lingua.bg.audit.StressComparison.Request;
import eu.ideya.lingua.bg.audit.StressComparison.Reviewed;
import eu.ideya.lingua.bg.audit.StressComparison.Side;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;

final class ComparisonCommand {
	private static final String USAGE = "Usage: lingua-bg-audit compare --a SIDE --b SIDE " +
		"[--map ROLE=ROLE] --from A|B [--findings jsonl|tsv --run DIR]\n";

	private final String[] args;
	private int next = 1;

	private ComparisonCommand(String[] args) {
		this.args = args;
	}

	private interface Selection {
		Side load() throws IOException, SourceCollection.LoadException;
	}

	private boolean at(String option) {
		return next < args.length && option.equals(args[next]);
	}

	private String take() {
		if (next == args.length) throw new IllegalArgumentException();
		return args[next++];
	}

	private void expect(String option) {
		if (!take().equals(option)) throw new IllegalArgumentException();
	}

	private Path path() {
		String value = take();
		if (!LocalFiles.local(value)) throw new IllegalArgumentException();
		return Path.of(value);
	}

	private Selection side() {
		if (at("--collection")) {
			take();
			var file = path();
			expect("--root");
			var root = path();
			return () -> {
				LocalFiles.regular(file);
				try (var stream = Files.newInputStream(file)) {
					return new Reviewed(SourceCollection.load(stream), root);
				}
			};
		}
		expect("--input");
		var file = path();
		expect("--format");
		var format = switch (take()) {
			case "text" -> StressCoverage.Format.TEXT;
			case "hunspell-dic" -> StressCoverage.Format.HUNSPELL_DIC;
			default -> throw new IllegalArgumentException();
		};
		var members = new ArrayList<String>();
		while (at("--member")) {
			take();
			members.add(take());
		}
		expect("--language");
		String language = take();
		expect("--role");
		var direct = new Direct(file, format, members, language, take());
		return () -> direct;
	}

	private Request parse() throws IOException, SourceCollection.LoadException {
		expect("--a");
		var a = side();
		expect("--b");
		var b = side();
		Mapping mapping = null;
		if (at("--map")) {
			take();
			var roles = take().split("=", -1);
			if (roles.length != 2) throw new IllegalArgumentException();
			mapping = new Mapping(roles[0], roles[1]);
		}
		expect("--from");
		var from = Direction.valueOf(take());
		Findings findings = null;
		if (at("--findings")) {
			take();
			var format = switch (take()) {
				case "jsonl" -> Format.JSONL;
				case "tsv" -> Format.TSV;
				default -> throw new IllegalArgumentException();
			};
			expect("--run");
			findings = new Findings(format, path());
		}
		if (next != args.length) throw new IllegalArgumentException();
		return new Request(a.load(), b.load(), mapping, from, Limits.DEFAULT, findings);
	}

	static int run(String[] args) {
		String code;
		try {
			var summary = StressComparison.compare(new ComparisonCommand(args).parse());
			System.out.writeBytes((ComparisonReport.summary(summary) + "\n").getBytes(UTF_8));
			return 0;
		} catch (IllegalArgumentException e) {
			System.err.writeBytes(USAGE.getBytes(UTF_8));
			return 2;
		} catch (ComparisonException e) {
			code = e.code();
		} catch (SourceCollection.LoadException e) {
			code = e.reason().name();
		} catch (IOException | RuntimeException e) {
			code = "INPUT_IO";
		}
		System.err.writeBytes((code + "\n").getBytes(UTF_8));
		return 1;
	}
}
