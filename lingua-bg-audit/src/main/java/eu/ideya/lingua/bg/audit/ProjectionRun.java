package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.interchange.ContainerOptions;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import eu.ideya.lingua.bg.interchange.ExtractionSummary;
import eu.ideya.lingua.bg.interchange.JsonValue;
import eu.ideya.lingua.bg.interchange.JsonValue.ArrayValue;
import eu.ideya.lingua.bg.interchange.JsonValue.NullValue;
import eu.ideya.lingua.bg.interchange.JsonValue.NumberValue;
import eu.ideya.lingua.bg.interchange.JsonValue.ObjectValue;
import eu.ideya.lingua.bg.interchange.JsonValue.StringValue;
import eu.ideya.lingua.bg.interchange.ResourceLocation;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;

/** One synchronous extraction. Only RECORDS may hold a value for its following range. */
final class ProjectionRun {
	private final ProjectedInput input;
	private final ArtifactPass file;
	private final StressCounts counts;
	private final Mode mode;
	final MessageDigest digest = Fingerprint.digest();
	String failure = "RECORD_FAILED";

	private long sequence;
	private boolean failed;
	private String id;
	private String config;
	private Map<String, JsonValue> success;
	private long lines;

	private ResourceLocation location;
	private long payload;
	private long record;
	private long completed;
	private JsonValue pending;

	ProjectionRun(ProjectedInput input, ArtifactPass file, StressCounts counts, Mode mode) {
		this.input = input;
		this.file = file;
		this.counts = counts;
		this.mode = mode;
	}

	private static void check(boolean valid) {
		if (!valid) throw new IllegalArgumentException();
	}

	private static String text(JsonValue value) {
		return ((StringValue) value).value();
	}

	private static long number(Map<String, JsonValue> row, String key) {
		return Long.parseLong(((NumberValue) row.get(key)).token());
	}

	void data(Map<String, JsonValue> row) {
		check(!failed && sequence >= 2 && success == null && pending == null && row.size() == 1);
		var value = row.get(input.target());
		check(input.xml() ? value instanceof ArrayValue : value instanceof StringValue);
		lines = Math.incrementExact(lines);
		if (mode == Mode.RECORDS) {
			check(location != null);
			pending = value;
		} else {
			deliver(value);
		}
	}

	private void deliver(JsonValue value) {
		if (value instanceof ArrayValue array) {
			int index = 0;
			for (var element : array.elements()) {
				index++;
				counts.accept(text(element), location, record, mode == Mode.RECORDS ? index : null);
			}
		} else {
			counts.accept(text(value), location, record, null);
		}
	}

	void event(Map<String, JsonValue> row) {
		check(!failed && success == null && number(row, "schemaVersion") == 1);
		sequence = Math.incrementExact(sequence);
		check(number(row, "seq") == sequence);
		var event = text(row.get("event"));
		var runId = text(row.get("runId"));
		if (sequence == 1) {
			check(event.equals("start") && text(row.get("mode")).equals(mode.name()));
			id = runId;
			config = text(row.get("configSha256"));
			check(config.matches("[0-9a-f]{64}"));
			return;
		}
		check(id.equals(runId));
		if (event.equals("failure")) {
			failed = true;
			var reason = text(row.get("reason"));
			var stage = text(row.get("stage"));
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
		switch (event) {
			case "payload" -> begin(row);
			case "record" -> complete(row);
			case "success" -> {
				boundary();
				success = row;
			}
			default -> throw new IllegalArgumentException();
		}
	}

	private void boundary() {
		check(pending == null);
		if (input.header() && payload > 0) check(record > 0);
	}

	private void begin(Map<String, JsonValue> row) {
		boundary();
		check(mode == Mode.RECORDS);
		payload = Math.incrementExact(payload);
		check(number(row, "payload") == payload);
		record = 0;
		var steps = new ArrayList<ResourceLocation.Step>();
		int archives = 0;
		for (var item : ((ArrayValue) row.get("steps")).elements()) {
			var step = ((ObjectValue) item).members();
			var name = text(step.get("layer")).toUpperCase(Locale.ROOT);
			var kind = ContainerOptions.Mode.valueOf(name);
			long position = 0;
			switch (kind) {
				case ZIP, TAR -> {
					archives++;
					position = number(step, "position");
					check(position > 0);
				}
				case GZIP, BZIP2, XZ -> check(step.get("position") == NullValue.INSTANCE);
				default -> throw new IllegalArgumentException();
			}
			steps.add(new ResourceLocation.Step(kind, position, null));
		}
		check(archives == input.container().members().size());
		check(steps.size() <= input.container().maxDepth());
		location = new ResourceLocation(file.path(), steps);
	}

	private void complete(Map<String, JsonValue> row) {
		check(mode == Mode.RECORDS && location != null && number(row, "payload") == payload);
		record = Math.incrementExact(record);
		completed = Math.incrementExact(completed);
		check(number(row, "input") == record);
		if (input.header() && record == 1) {
			check(pending == null && row.get("firstOutput") == NullValue.INSTANCE);
			check(number(row, "outputCount") == 0);
		} else {
			check(pending != null && number(row, "firstOutput") == lines);
			check(number(row, "outputCount") == 1);
			deliver(pending);
			pending = null;
		}
	}

	void verify(ExtractionSummary result, long bytes) {
		check(success != null && id.equals(result.runId().toString()));
		check(config.equals(result.configSha256()));
		check(result.inputBytes() == file.fingerprint().bytes());
		check(result.inputSha256().equals(file.fingerprint().sha256()));
		check(bytes == result.outputBytes() && bytes == number(success, "outputBytes"));
		var hash = HexFormat.of().formatHex(digest.digest());
		check(hash.equals(result.outputSha256()) && hash.equals(text(success.get("outputSha256"))));

		var totals = ((ObjectValue) success.get("totals")).members();
		check(result.payloads() == number(totals, "payloads"));
		check(result.decoded() == number(totals, "decoded"));
		check(result.completed() == number(totals, "completed"));
		check(result.filtered() == number(totals, "filtered"));
		check(result.accepted() == number(totals, "accepted"));
		check(result.filtered() == (input.header() ? result.payloads() : 0));
		check(result.decoded() == result.completed() && result.accepted() == lines);
		check(Math.addExact(result.filtered(), lines) == result.completed());
		if (mode == Mode.RECORDS) {
			check(result.payloads() == payload && result.completed() == completed);
		}
		if (result.payloads() == 0) failure = "SELECTION_FAILED";
		check(result.payloads() > 0);
		counts.projected(result.payloads(), result.filtered());
	}
}
