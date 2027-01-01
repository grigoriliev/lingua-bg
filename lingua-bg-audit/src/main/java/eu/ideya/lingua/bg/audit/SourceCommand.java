package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.audit.ScopeViolation.Reason;
import eu.ideya.lingua.bg.audit.UsagePolicy.Evidence;
import eu.ideya.lingua.bg.audit.UsagePolicy.Operation;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Locale;
import java.util.TreeSet;

final class SourceCommand {
	private static final String USAGE =
		"Usage: lingua-bg-audit source (validate|explain) --manifest FILE\n";

	private SourceCommand() {}

	private static boolean local(String value) {
		return !value.isBlank() && !value.startsWith("-") &&
			(!value.matches("(?s)[A-Za-z][A-Za-z0-9+.-]*:.*") ||
			java.io.File.separatorChar == '\\' && value.matches("[A-Za-z]:.*"));
	}

	private static int verify(String[] args) {
		if (
			args.length != 8 ||
			!args[2].equals("--collection") || !local(args[3]) ||
			!args[4].equals("--root") || !local(args[5]) ||
			!args[6].equals("--run") || !local(args[7])
		) {
			write(System.err,
				"Usage: lingua-bg-audit source verify --collection FILE --root DIR --run DIR\n");
			return 2;
		}
		try {
			var file = Path.of(args[3]);
			LocalFiles.regular(file);
			SourceCollection collection;
			try (var input = Files.newInputStream(file)) {
				collection = SourceCollection.load(input);
			}
			SourceVerification.verify(collection, Path.of(args[5]), Path.of(args[7]));
			write(System.out, "VERIFIED\n");
			return 0;
		} catch (SourceCollection.LoadException e) {
			return error(e.reason().name());
		} catch (VerificationException e) {
			return error(e.code());
		} catch (IOException | RuntimeException e) {
			return error("INPUT_IO");
		}
	}

	static int run(String[] args) {
		if (args.length > 1 && args[1].equals("verify")) return verify(args);
		if (
			args.length != 4 ||
			!(args[1].equals("validate") || args[1].equals("explain")) ||
			!args[2].equals("--manifest") ||
			!local(args[3])
		) {
			write(System.err, USAGE);
			return 2;
		}

		SourceManifest manifest;
		try {
			var file = Path.of(args[3]);
			if (!Files.isRegularFile(file)) {
				return error("MANIFEST_IO");
			}
			try (var input = Files.newInputStream(file)) {
				manifest = SourceManifest.load(input);
			}
		} catch (SourceManifest.LoadException e) {
			return error(e.reason().name());
		} catch (IOException | RuntimeException e) {
			return error("MANIFEST_IO");
		}

		Reason blocked = null;
		try {
			ScopeValidator.baseline(manifest);
		} catch (ScopeViolation e) {
			blocked = e.reason();
		}
		if (args[1].equals("validate")) {
			if (blocked != null) {
				return error(blocked.name());
			}
			write(System.out, "VALID\n");
		} else {
			write(System.out, explain(manifest, blocked));
		}
		return 0;
	}

	private static int error(String code) {
		write(System.err, code + "\n");
		return 1;
	}

	private static void write(PrintStream stream, String message) {
		stream.writeBytes(message.getBytes(StandardCharsets.UTF_8));
		stream.flush();
	}

	private static String explain(SourceManifest manifest, Reason blocked) {
		var source = manifest.identity();
		var policy = manifest.policy();
		var report = new StringBuilder();
		report.append("Source ").append(source.id()).append('\n');
		report.append("Release ").append(source.release()).append('\n');
		report.append("Layer ").append(source.layer().id()).append('\n');
		report.append("Language ").append(policy.language()).append('\n');
		for (var op : Operation.values()) {
			String name = op.name();
			report.append(name.charAt(0)).append(name.substring(1).toLowerCase(Locale.ROOT));
			report.append(' ').append(summary(policy, op, blocked)).append('\n');
		}
		var excluded = new ArrayList<String>();
		var evidence = policy.evidence();
		if (!evidence.order()) {
			excluded.add("record-order");
		}
		if (!evidence.identifiers()) {
			excluded.add("record-identifiers");
		}
		if (!evidence.positions()) {
			excluded.add("source-positions");
		}
		report.append("Excluded ").append(excluded.isEmpty() ? "none" : String.join(" ", excluded));
		report.append('\n');
		if (blocked != null) {
			report.append("Reason ").append(blocked).append('\n');
		}
		return report.toString();
	}

	private static String summary(UsagePolicy policy, Operation op, Reason blocked) {
		if (blocked != null) {
			return status(blocked);
		}
		var fields = new TreeSet<>(policy.limit(Operation.PROCESS));
		try {
			if (op == Operation.REDISTRIBUTE) {
				ScopeValidator.permission(policy, Operation.EXPORT);
				fields.retainAll(policy.limit(Operation.EXPORT));
			}
			ScopeValidator.permission(policy, op);
			fields.retainAll(policy.limit(op));
		} catch (ScopeViolation e) {
			return status(e.reason());
		}
		boolean restricted = !fields.equals(policy.allowedFields()) ||
			op == Operation.TRACE && !policy.evidence().equals(Evidence.RECORD_LINKS);
		String label = restricted ? "RESTRICTED" : "PERMITTED";
		return fields.isEmpty() ? "RESTRICTED" : label + " " + String.join(" ", fields);
	}

	private static String status(Reason reason) {
		return reason == Reason.PERMISSION_DENIED ? "PROHIBITED" : "UNRESOLVED";
	}
}
