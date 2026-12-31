package eu.ideya.lingua.bg.interchange;

import eu.ideya.lingua.bg.interchange.ExtractionReport.Fields;
import eu.ideya.lingua.bg.interchange.JsonValue.ArrayValue;
import eu.ideya.lingua.bg.interchange.JsonValue.BooleanValue;
import eu.ideya.lingua.bg.interchange.JsonValue.NumberValue;
import eu.ideya.lingua.bg.interchange.JsonValue.ObjectValue;
import eu.ideya.lingua.bg.interchange.JsonValue.StringValue;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/** Immutable version 1 projection. Safe to share across concurrent runs. */
public final class ResourceProfile {
	private static final JsonFormatOptions LIMITS = new JsonFormatOptions(
		JsonFormatOptions.Mode.DOCUMENT, 1 << 20, 32
	);

	record Field(String target, String selector, JsonValue value) {}

	final ContainerOptions container;
	final ExtractionDeclaration declared;
	final String format;
	final TextFormatOptions text;
	final JsonFormatOptions json;
	final XmlFormatOptions xml;
	final RdfFormatOptions rdf;
	final boolean header;
	final List<Field> fields;

	/**
	 * Borrow a strict UTF-8 JSON stream (one document, at most 1 MiB and 32 levels).
	 * Reads at most one extra byte to detect overflow. Never opens a resource.
	 * @throws ProfileException for malformed JSON or invalid settings
	 * @throws IOException for failures reading the supplied stream
	 */
	public static ResourceProfile load(InputStream input) throws IOException {
		byte[] bytes = input.readNBytes(LIMITS.maxRecordBytes() + 1);
		var reader = JsonFormats.registry(LIMITS).reader(JsonFormats.JSON).orElseThrow();
		var document = new ArrayList<JsonValue>(1);
		try {
			reader.read(new ByteArrayInputStream(bytes), document::add);
			return new ResourceProfile(new Properties(document.getFirst()));
		} catch(RecordFormatException e) {
			throw new ProfileException("Invalid profile JSON: " + e.reason());
		} catch(IllegalArgumentException e) {
			throw new ProfileException("Invalid profile settings");
		}
	}

	private ResourceProfile(Properties root) throws IOException {
		if(!new NumberValue("1").equals(root.take("schemaVersion"))) {
			throw new ProfileException("Unsupported profile version");
		}
		var resource = new Properties(root.take("resource"));
		container = container(root.take("container"));
		var input = new Properties(root.take("input"));
		format = input.string("format");
		boolean row = format.equals("csv") || format.equals("tsv");
		header = row && input.flag("header");
		var t = TextFormatOptions.DEFAULT;
		var j = JsonFormatOptions.DEFAULT;
		var x = XmlFormatOptions.DEFAULT;
		var r = RdfFormatOptions.DEFAULT;
		switch(format) {
			case "ttl", "nt", "nq" -> {
				text = t;
				json = j;
				r = new RdfFormatOptions(
					(int) input.limit("maxRecordBytes", r.maxRecordBytes()),
					format.equals("ttl") ? input.optional("baseIri") : null
				);
			}
			case "xml" -> {
				text = t;
				json = j;
				var path = input.take("recordPath");
				var names = path == null ? List.<XmlName>of() : xmlNames(path);
				if(path != null && names.isEmpty()) throw invalid();
				x = new XmlFormatOptions(
					(int) input.limit("maxRecordBytes", x.maxRecordBytes()),
					(int) input.limit("maxDepth", x.maxDepth()),
					names,
					null
				);
			}
			case "hunspell-aff", "hunspell-dic", "conllu", "text", "csv", "tsv" -> {
				text = new TextFormatOptions(
					input.flag("stripInitialBom"),
					(int) input.limit("maxRecordBytes", t.maxRecordBytes()),
					row ? (int) input.limit("maxFields", t.maxFields()) : t.maxFields()
				);
				json = j;
			}
			case "json", "jsonl" -> {
				text = t;
				json = new JsonFormatOptions(
					format.equals("json") ? input.mode("mode", j.mode()) : j.mode(),
					(int) input.limit("maxRecordBytes", j.maxRecordBytes()),
					(int) input.limit("maxDepth", j.maxDepth())
				);
			}
			default -> throw invalid();
		}
		xml = x;
		rdf = r;
		input.finish();
		fields = fields(array(root.take("fields")));
		declared = new ExtractionDeclaration(
			resource.string("id"),
			resource.optional("release"),
			resource.optional("sourceRef"),
			resource.optional("rightsRef"),
			root.string("id"),
			root.string("version"),
			projectionDigest(),
			null
		);
		resource.finish();
		root.finish();
	}

	private String projectionDigest() throws IOException {
		var ordered = fields.stream().<JsonValue>map(field -> new Fields()
			.add("target", field.target()).add(field.selector(), field.value()).build()).toList();
		var projection = new Fields().add("schemaVersion", 1).add("header", header)
			.add("fields", new ArrayValue(ordered)).build();
		return ExtractionReport.hash(projection);
	}

	private static ContainerOptions container(JsonValue value) throws ProfileException {
		var defaults = ContainerOptions.DEFAULT;
		if(value == null) return defaults;
		var options = new Properties(value);
		var members = new ArrayList<String>();
		var names = options.take("members");
		if(names != null) {
			for(var name : array(names)) members.add(stringValue(name));
		}
		var result = new ContainerOptions(
			options.mode("outer", defaults.outer()),
			(int) options.limit("maxDepth", defaults.maxDepth()),
			options.limit("maxEntries", defaults.maxEntries()),
			options.limit("maxBytes", defaults.maxBytes()),
			members
		);
		options.finish();
		return result;
	}

	private static List<XmlName> xmlNames(JsonValue value) throws ProfileException {
		var names = new ArrayList<XmlName>();
		for(var step : array(value)) {
			String raw = stringValue(step);
			int split = raw.lastIndexOf('}');
			XmlName name;
			if(raw.startsWith("{")) {
				if(split < 2) throw invalid();
				name = new XmlName(raw.substring(1, split), raw.substring(split + 1));
			} else {
				name = new XmlName(raw);
			}
			if(!XmlEncoding.valid(name)) throw invalid();
			names.add(name);
		}
		return names;
	}

	private List<Field> fields(List<JsonValue> values) throws ProfileException {
		if(values.isEmpty()) throw invalid();
		String standard = switch(format) {
			case "text" -> "line";
			case "csv", "tsv" -> header ? "column" : "index";
			default -> "path";
		};
		var targets = new HashSet<String>();
		var result = new ArrayList<Field>();
		for(var item : values) {
			var field = new Properties(item);
			var target = field.string("target");
			if(target.isBlank() || !targets.add(target)) throw invalid();
			String selector = format.equals("xml") && field.remaining.containsKey("texts")
				? "texts" : standard;
			var value = field.take(selector);
			switch(selector) {
				case "line" -> {
					if(!new BooleanValue(true).equals(value)) throw invalid();
				}
				case "column" -> {
					if(stringValue(value).isEmpty()) throw invalid();
				}
				case "index" -> integer(value, 1, text.maxFields());
				case "texts" -> xmlNames(value);
				case "path" -> {
					for(var step : array(value)) {
						if(!(step instanceof StringValue)) integer(step, 0, Integer.MAX_VALUE);
					}
				}
			}
			field.finish();
			result.add(new Field(target, selector, value));
		}
		return List.copyOf(result);
	}

	private static ProfileException invalid() {
		return new ProfileException("Invalid profile settings");
	}

	private static String stringValue(JsonValue value) throws ProfileException {
		if(value instanceof StringValue s) return s.value();
		throw invalid();
	}

	private static List<JsonValue> array(JsonValue value) throws ProfileException {
		if(value instanceof ArrayValue a) return a.elements();
		throw invalid();
	}

	private static long integer(JsonValue value, int min, long max) throws ProfileException {
		if(!(value instanceof NumberValue n) || n.token().startsWith("-")) throw invalid();
		long number = Long.parseLong(n.token());
		if(number < min || number > max) throw invalid();
		return number;
	}

	// Consume only applicable options. Java null means absent, distinct from JSON null.
	private static final class Properties {
		private final Map<String, JsonValue> remaining;

		Properties(JsonValue value) throws ProfileException {
			if(!(value instanceof ObjectValue object)) throw invalid();
			remaining = new HashMap<>(object.members());
		}

		JsonValue take(String key) {
			return remaining.remove(key);
		}

		void finish() throws ProfileException {
			if(!remaining.isEmpty()) throw invalid();
		}

		String string(String key) throws ProfileException {
			return stringValue(take(key));
		}

		String optional(String key) throws ProfileException {
			var value = take(key);
			return value == null ? null : stringValue(value);
		}

		boolean flag(String key) throws ProfileException {
			var value = take(key);
			if(value == null) return false;
			if(value instanceof BooleanValue b) return b.value();
			throw invalid();
		}

		long limit(String key, long max) throws ProfileException {
			var value = take(key);
			return value == null ? max : integer(value, 1, max);
		}

		<E extends Enum<E>> E mode(String key, E fallback) throws ProfileException {
			var name = optional(key);
			return name == null ? fallback : Enum.valueOf(fallback.getDeclaringClass(), name);
		}
	}
}
