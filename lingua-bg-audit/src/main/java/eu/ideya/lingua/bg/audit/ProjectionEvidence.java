package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.audit.LexicalFeatureCoverage.Progress;
import eu.ideya.lingua.bg.interchange.ContainerOptions;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import eu.ideya.lingua.bg.interchange.ExtractionSummary;
import eu.ideya.lingua.bg.interchange.JsonValue;
import eu.ideya.lingua.bg.interchange.JsonValue.NumberValue;
import eu.ideya.lingua.bg.interchange.JsonValue.ObjectValue;
import eu.ideya.lingua.bg.interchange.JsonValue.StringValue;
import eu.ideya.lingua.bg.interchange.ResourceProfile;
import eu.ideya.lingua.bg.interchange.ResourceProfiles;
import eu.ideya.lingua.bg.interchange.ResourceSource;
import java.io.IOException;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

/** Shared framing and reconciliation for one reviewed extraction. */
abstract class ProjectionEvidence {
	final ArtifactPass file;
	final Mode mode;
	private final boolean header;
	Progress failureProgress;
	final MessageDigest digest = Fingerprint.digest();
	String failure = "RECORD_FAILED";

	private long sequence;
	private boolean failed;
	private String id;
	private String config;
	private Map<String, JsonValue> success;
	long lines;

	ProjectionEvidence(ArtifactPass file, Mode mode, boolean header) {
		this.file = file;
		this.mode = mode;
		this.header = header;
	}

	ExtractionSummary extract(
		ResourceProfile profile, ContainerOptions container
	) throws IOException {
		var source = new ResourceSource(file.path());
		// With no names Interchange would otherwise select every leaf of an archive.
		if (container.members().isEmpty()) {
			failure = "SELECTION_FAILED";
			if (source.inspect(container).matches("(.*[+])?(zip|tar)")) throw new IOException();
			failure = "RECORD_FAILED";
		}
		var frames = new ProjectionSink(this::data);
		try (var report = new ProjectionSink(this::event);
			 var data = new DigestOutputStream(frames, digest)) {
			var summary = ResourceProfiles.run(profile, source, data, report, mode, null);
			verify(summary, frames.bytesWritten);
			return summary;
		}
	}

	static void check(boolean valid) {
		if (!valid) throw new IllegalArgumentException();
	}

	static String text(JsonValue value) {
		return ((StringValue) value).value();
	}

	static long number(Map<String, JsonValue> row, String key) {
		return Long.parseLong(((NumberValue) row.get(key)).token());
	}

	final void data(Map<String, JsonValue> row) {
		check(!failed && sequence >= 2 && success == null);
		lines = Math.incrementExact(lines);
		accept(row);
	}

	abstract void accept(Map<String, JsonValue> row);

	void recordEvent(String event, Map<String, JsonValue> row) {
		throw new IllegalArgumentException();
	}

	void boundary() {}

	private Progress totals(Map<String, JsonValue> row) {
		var totals = ((ObjectValue) row.get("totals")).members();
		return new Progress(
			number(totals, "payloads"),
			number(totals, "decoded"),
			number(totals, "completed"),
			number(totals, "filtered"),
			number(totals, "accepted")
		);
	}

	void event(Map<String, JsonValue> row) {
		failureProgress = null;
		check(!failed && success == null && number(row, "schemaVersion") == 1);
		sequence = Math.incrementExact(sequence);
		check(number(row, "seq") == sequence);
		var event = text(row.get("event"));
		var runId = text(row.get("runId"));
		if (sequence == 1) {
			check(event.equals("start") && text(row.get("mode")).equals(mode.name()));
			id = runId;
			check(UUID.fromString(id).toString().equals(id));
			config = text(row.get("configSha256"));
			check(config.matches("[0-9a-f]{64}"));
			return;
		}
		check(id.equals(runId));
		if (event.equals("failure")) {
			failed = true;
			var p = totals(row);
			check(p.decoded() - p.completed() <= 1 && p.accepted() <= lines);
			check(p.filtered() <= (header ? p.payloads() : 0));
			check(p.payloads() > 0 || p.decoded() == 0);
			var reason = text(row.get("reason"));
			var stage = text(row.get("stage"));
			if (sequence > 2 && mode == Mode.SUMMARY) {
				check(!header || p.payloads() - p.filtered() <= 1);
				if (p.decoded() > p.completed()) {
					check(stage.equals("TRANSFORM") || stage.equals("WRITE"));
				}
				check(row.get("position") == JsonValue.NullValue.INSTANCE);
				check(p.accepted() == lines || stage.equals("WRITE") && lines - p.accepted() == 1);
				failureProgress = p;
			}
			if (reason.equals("SOURCE_CHANGED")) failure = "DIGEST_MISMATCH";
			// A container can hit its byte limit while the reader pulls a payload.
			else if (stage.equals("TRAVERSAL") || stage.equals("READ") && reason.equals("IO")) {
				failure = "SELECTION_FAILED";
			}
			return;
		}
		if (sequence == 2) {
			check(event.equals("source"));
			var actual = new Fingerprint(number(row, "inputBytes"), text(row.get("inputSha256")));
			if (!file.fingerprint().equals(actual)) {
				failure = "DIGEST_MISMATCH";
				throw new IllegalArgumentException();
			}
			return;
		}
		if (event.equals("success")) {
			boundary();
			success = row;
		} else {
			check(mode == Mode.RECORDS);
			recordEvent(event, row);
		}
	}

	static Progress progress(ExtractionSummary s) {
		return new Progress(s.payloads(), s.decoded(), s.completed(), s.filtered(), s.accepted());
	}

	void verify(ExtractionSummary result, long bytes) {
		check(success != null && id.equals(result.runId().toString()));
		check(config.equals(result.configSha256()));
		check(result.inputBytes() == file.fingerprint().bytes());
		check(result.inputSha256().equals(file.fingerprint().sha256()));
		check(bytes == result.outputBytes() && bytes == number(success, "outputBytes"));
		var hash = HexFormat.of().formatHex(digest.digest());
		check(hash.equals(result.outputSha256()) && hash.equals(text(success.get("outputSha256"))));

		var p = totals(success);
		check(p.equals(progress(result)));
		check(p.filtered() == (header ? p.payloads() : 0));
		check(p.decoded() == p.completed() && p.accepted() == lines);
		if (p.payloads() == 0) failure = "SELECTION_FAILED";
		check(p.payloads() > 0);
	}
}
