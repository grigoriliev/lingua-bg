package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.interchange.ContainerOptions;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import eu.ideya.lingua.bg.interchange.ExtractionSummary;
import eu.ideya.lingua.bg.interchange.JsonValue;
import eu.ideya.lingua.bg.interchange.JsonValue.ArrayValue;
import eu.ideya.lingua.bg.interchange.JsonValue.NullValue;
import eu.ideya.lingua.bg.interchange.JsonValue.ObjectValue;
import eu.ideya.lingua.bg.interchange.JsonValue.StringValue;
import eu.ideya.lingua.bg.interchange.ResourceLocation;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;

/** One synchronous extraction. Only RECORDS may hold a value for its following range. */
final class ProjectionRun extends ProjectionEvidence {
	private final ProjectedInput input;
	private final StressCounts counts;

	private ResourceLocation location;
	private long payload;
	private long record;
	private long completed;
	private JsonValue pending;

	ProjectionRun(ProjectedInput input, ArtifactPass file, StressCounts counts, Mode mode) {
		super(file, mode, input.header());
		this.input = input;
		this.counts = counts;
	}

	@Override
	void accept(Map<String, JsonValue> row) {
		check(pending == null && row.size() == 1);
		var value = row.get(input.target());
		check(input.xml() ? value instanceof ArrayValue : value instanceof StringValue);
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

	@Override
	void recordEvent(String event, Map<String, JsonValue> row) {
		switch (event) {
			case "payload" -> begin(row);
			case "record" -> complete(row);
			default -> throw new IllegalArgumentException();
		}
	}

	@Override
	void boundary() {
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

	@Override
	void verify(ExtractionSummary result, long bytes) {
		super.verify(result, bytes);
		if (mode == Mode.RECORDS) {
			check(result.payloads() == payload && result.completed() == completed);
		}
		counts.projected(result.payloads(), result.filtered());
	}
}
