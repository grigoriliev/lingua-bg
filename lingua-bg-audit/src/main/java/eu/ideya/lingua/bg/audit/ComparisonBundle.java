package eu.ideya.lingua.bg.audit;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

import com.google.gson.JsonObject;
import eu.ideya.lingua.bg.audit.StressComparison.Format;
import eu.ideya.lingua.bg.interchange.RecordFormatException;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

final class ComparisonBundle {
	private ComparisonBundle() {}

	@FunctionalInterface
	interface Encoder {
		long write(OutputStream output) throws IOException;
	}

	private static String filename(Format format) {
		return format == Format.JSONL ? "findings.jsonl" : "findings.tsv";
	}

	private static JsonObject receipt(Format format, Fingerprint data, Fingerprint report) {
		var row = new JsonObject();
		row.addProperty("schemaVersion", 1);
		row.addProperty("mode", format.name());
		row.addProperty("findingsBytes", data.bytes());
		row.addProperty("findingsSha256", data.sha256());
		row.addProperty("reportBytes", report.bytes());
		row.addProperty("reportSha256", report.sha256());
		return row;
	}

	static void publish(
		Comparison c, EvidenceFile.Factory factory, Encoder writer
	) throws ComparisonException, VerificationException {
		var run = c.request.findings().runDirectory();
		var format = c.request.format();
		boolean created = false;
		boolean complete = false;
		try {
			var parent = LocalFiles.directory(run.toAbsolutePath().getParent());
			for (var reviews : c.inputs.controls) {
				if (parent.startsWith(reviews.root())) throw new IOException();
			}
			Files.createDirectory(run);
			created = true;
			var data = new EvidenceFile(run.resolve(filename(format)), factory);
			long rows;
			try (data) {
				rows = writer.write(data);
			}
			var fingerprint = data.confirm();
			var report = new EvidenceFile(run.resolve("report.json"), factory);
			try (report) {
				report.write(ComparisonReport.report(c, rows, fingerprint));
			}
			var expected = receipt(format, fingerprint, report.confirm());
			var receipt = new EvidenceFile(run.resolve("complete.json"), factory);
			try (receipt) {
				receipt.write(expected);
			}
			receipt.confirm();
			check(run);
			complete = true;
		} catch (RecordFormatException e) {
			throw new ComparisonException(
				e.reason() == RecordFormatException.Reason.LIMIT ? "LIMIT" : "OUTPUT_IO"
			);
		} catch (ArithmeticException e) {
			throw new ComparisonException("LIMIT");
		} catch (IOException | RuntimeException e) {
			throw new ComparisonException("OUTPUT_IO");
		} finally {
			if (created && !complete) {
				for (String name : List.of("complete.json", "report.json", filename(format), "")) {
					try {
						Files.deleteIfExists(run.resolve(name));
					} catch (IOException | RuntimeException ignored) {
						// Best effort in the attempt's private directory.
					}
				}
			}
		}
	}

	static void check(Path run) throws IOException {
		var file = run.resolve("complete.json");
		var report = run.resolve("report.json");
		LocalFiles.regular(file);
		LocalFiles.regular(report);
		boolean json = Files.exists(run.resolve(filename(Format.JSONL)), NOFOLLOW_LINKS);
		boolean tsv = Files.exists(run.resolve(filename(Format.TSV)), NOFOLLOW_LINKS);
		if (json == tsv) throw new IOException();
		var format = json ? Format.JSONL : Format.TSV;
		var data = run.resolve(filename(format));
		LocalFiles.regular(data);
		var expected = receipt(format, Fingerprint.read(data), Fingerprint.read(report));
		var bytes = (expected + "\n").getBytes(UTF_8);
		try (var input = Files.newInputStream(file)) {
			if (!Arrays.equals(bytes, input.readNBytes(bytes.length + 1))) throw new IOException();
		}
	}
}
