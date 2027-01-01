package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.audit.Comparison.Support;
import eu.ideya.lingua.bg.audit.Comparison.Vocabulary;
import eu.ideya.lingua.bg.audit.StressComparison.Decision;
import eu.ideya.lingua.bg.audit.StressComparison.Direction;
import eu.ideya.lingua.bg.interchange.DelimitedRow;
import eu.ideya.lingua.bg.interchange.JsonFormatOptions;
import eu.ideya.lingua.bg.interchange.JsonFormats;
import eu.ideya.lingua.bg.interchange.JsonValue;
import eu.ideya.lingua.bg.interchange.RecordSession;
import eu.ideya.lingua.bg.interchange.TextFormatOptions;
import eu.ideya.lingua.bg.interchange.TextFormats;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/** Build one finding at a time. Interchange enforces the exact encoded byte ceiling. */
final class ComparisonWriter {
	private final Comparison comparison;
	private final int limit;
	private long rows;

	ComparisonWriter(Comparison comparison) {
		this.comparison = comparison;
		limit = comparison.request.limits().rowBytes();
	}

	long write(OutputStream output) throws IOException {
		switch (comparison.request.format()) {
			case JSONL -> {
				var options = new JsonFormatOptions(JsonFormatOptions.Mode.DOCUMENT, limit, 32);
				var writer = JsonFormats.registry(options).streamingWriter(JsonFormats.JSONL);
				try (var session = writer.orElseThrow().open(output)) {
					json(session);
					session.finish();
				}
			}
			case TSV -> {
				var options = new TextFormatOptions(false, limit, 1);
				var writer = TextFormats.registry(options).streamingWriter(TextFormats.TSV);
				try (var session = writer.orElseThrow().open(output)) {
					for (var group : comparison.origin.words.values()) {
						if (group.decision != Decision.ABSENT) continue;
						for (var candidate : group.candidates) {
							session.accept(new DelimitedRow(List.of(candidate)));
							rows = Math.incrementExact(rows);
						}
					}
					session.finish();
				}
			}
		}
		return rows;
	}

	private void json(RecordSession<JsonValue> session) throws IOException {
		for (var entry : comparison.origin.words.entrySet()) {
			var decision = entry.getValue().decision;
			if (decision == null) continue;
			String key = entry.getKey();
			var row = new Row(limit);
			session.accept(row.object(
				"schemaVersion", 1,
				"kind", "decision",
				"from", comparison.request.from(),
				"language", "bg",
				"role", comparison.inputs.a.role,
				"spelling", key,
				"decision", decision,
				"a", row.patterns(comparison.a, key),
				"b", row.patterns(comparison.b, key)
			));
			rows = Math.incrementExact(rows);
		}
		for (var vocabulary : List.of(comparison.a, comparison.b)) {
			for (var entry : vocabulary.reviews.entrySet()) {
				var row = new Row(limit);
				var review = entry.getValue();
				var marks = new ArrayList<JsonValue>();
				for (var mark : review.marks()) {
					marks.add(row.object(
						"reason", mark.reason(), "nfdCodePointIndex", mark.nfdCodePointIndex()
					));
				}
				session.accept(row.object(
					"schemaVersion", 1,
					"kind", "malformed",
					"side", vocabulary.side,
					"candidate", entry.getKey(),
					"marks", new JsonValue.ArrayValue(marks),
					"count", review.support().count,
					"links", row.links(vocabulary.side, review.support())
				));
				rows = Math.incrementExact(rows);
			}
		}
	}

	// Charge a lower bound while building the tree, before allocating a large link array.
	private static final class Row {
		private int remaining;

		Row(int limit) { remaining = limit; }

		private void reserve(int bytes) {
			if (bytes > remaining) throw new ArithmeticException();
			remaining -= bytes;
		}

		private JsonValue object(Object... fields) {
			var values = new LinkedHashMap<String, JsonValue>();
			for (int i = 0; i < fields.length; i += 2) {
				String name = (String) fields[i];
				reserve(name.length() + 3);
				var value = switch (fields[i + 1]) {
					case JsonValue json -> json;
					case Number n -> new JsonValue.NumberValue(n.toString());
					case Boolean b -> new JsonValue.BooleanValue(b);
					default -> new JsonValue.StringValue(fields[i + 1].toString());
				};
				values.put(name, value);
			}
			return new JsonValue.ObjectValue(values);
		}

		private JsonValue patterns(Vocabulary vocabulary, String key) {
			var patterns = new ArrayList<JsonValue>();
			var group = vocabulary.words.get(key);
			if (group != null) {
				group.variants.forEach((positions, support) -> {
					reserve(positions.size());
					var numbers = positions.stream()
						.<JsonValue>map(p -> new JsonValue.NumberValue(p.toString())).toList();
					patterns.add(object(
						"positions", new JsonValue.ArrayValue(numbers),
						"count", support.count,
						"multiple", positions.size() > 1,
						"links", links(vocabulary.side, support)
					));
				});
			}
			return new JsonValue.ArrayValue(patterns);
		}

		private JsonValue links(Direction side, Support support) {
			var links = new ArrayList<JsonValue>();
			for (var link : support.links) {
				var layers = new ArrayList<JsonValue>();
				for (var layer : link.layers()) {
					layers.add(object("kind", layer.kind(), "position", layer.position()));
				}
				links.add(object(
					"side", side,
					"input", link.input(),
					"layers", new JsonValue.ArrayValue(layers),
					"record", link.record(),
					"subrecord", link.subrecord() == null ? JsonValue.NullValue.INSTANCE :
						link.subrecord(),
					"candidate", link.candidate()
				));
			}
			return new JsonValue.ArrayValue(links);
		}
	}
}
