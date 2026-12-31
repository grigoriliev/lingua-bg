package eu.ideya.lingua.bg.interchange;

import eu.ideya.lingua.bg.interchange.JsonValue.ArrayValue;
import eu.ideya.lingua.bg.interchange.JsonValue.ObjectValue;
import eu.ideya.lingua.bg.interchange.JsonValue.StringValue;
import java.io.IOException;
import java.io.OutputStream;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.UUID;

/** Version 1 wire order and the whitelist of fields allowed into reports. */
final class ExtractionReport implements AutoCloseable {
	private final RecordSession<JsonValue> session;
	private final Clock clock;
	private final UUID id;
	private final boolean records;
	private long sequence;
	private boolean broken;

	ExtractionReport(OutputStream report, Clock clock, UUID id, ExtractionRequest.Mode mode)
		throws IOException {
		session = JsonFormats.registry().streamingWriter(JsonFormats.JSONL)
			.orElseThrow().open(report);
		this.clock = clock;
		this.id = id;
		records = mode == ExtractionRequest.Mode.RECORDS;
	}

	static final class Fields {
		private final LinkedHashMap<String, JsonValue> values = new LinkedHashMap<>();

		Fields add(String key, Object value) {
			values.put(key, switch(value) {
				case null -> JsonValue.NullValue.INSTANCE;
				case JsonValue json -> json;
				case String text -> new StringValue(text);
				case Enum<?> label -> new StringValue(label.name());
				case Number n -> new JsonValue.NumberValue(n.toString());
				case Boolean b -> new JsonValue.BooleanValue(b);
				default -> throw new IllegalArgumentException("Unexpected report value");
			});
			return this;
		}

		ObjectValue build() {
			return new ObjectValue(values);
		}
	}

	static String hash(JsonValue value) throws IOException {
		var bytes = new ExtractionBytes(OutputStream.nullOutputStream());
		var options = new JsonFormatOptions(
			JsonFormatOptions.Mode.DOCUMENT, Integer.MAX_VALUE, 128
		);
		new JsonCodec("json", 1, options).encode(value).writeTo(bytes);
		return bytes.finish();
	}

	private static ObjectValue codec(
		ExtractionRequest.Codec<?> codec, boolean input, ExtractionOptions options
	) throws IOException {
		String format = codec.format().id();
		var fields = new Fields().add("format", format).add("encoding", "UTF-8");
		if(format.equals("ttl") || format.equals("nt") || format.equals("nq")) {
			var rdf = input ? options.rdfReader() : options.rdfWriter();
			fields.add("maxRecordBytes", rdf.maxRecordBytes());
			if(input && format.equals("ttl")) {
				var base = rdf.baseIri();
				fields.add("baseIriSha256", base == null ? null : hash(new StringValue(base)));
			}
		} else if(format.equals("xml")) {
			var xml = input ? options.xmlReader() : options.xmlWriter();
			fields.add("maxRecordBytes", xml.maxRecordBytes()).add("maxDepth", xml.maxDepth());
			if(input) {
				var names = xml.recordPath().stream()
					.<JsonValue>map(name -> new StringValue(name.expanded())).toList();
				fields.add("recordPathSha256", names.isEmpty() ? null : hash(new ArrayValue(names)));
			} else {
				var wrapper = xml.wrapper();
				fields.add("wrapperSha256", wrapper == null ? null :
					hash(new StringValue(wrapper.expanded())));
			}
		} else if(format.equals("json") || format.equals("jsonl")) {
			var json = codec.json();
			fields.add("maxRecordBytes", json.maxRecordBytes()).add("maxDepth", json.maxDepth());
			if(format.equals("json")) fields.add("mode", json.mode());
		} else {
			var text = codec.text();
			fields.add("maxRecordBytes", text.maxRecordBytes());
			if(format.equals("csv") || format.equals("tsv")) {
				fields.add("maxFields", text.maxFields());
			}
			if(input) fields.add("stripInitialBom", text.stripInitialBom());
		}
		return fields.build();
	}

	private static ObjectValue settings(
		ExtractionRequest<?, ?> request, ExtractionOptions codecs
	) throws IOException {
		var options = request.container();
		var names = options.members().stream().<JsonValue>map(StringValue::new).toList();
		var container = new Fields().add("outer", options.outer())
			.add("maxDepth", options.maxDepth()).add("maxEntries", options.maxEntries())
			.add("maxBytes", options.maxBytes()).add("selectorSha256", hash(new ArrayValue(names)));
		var d = request.declared();
		var transform = new Fields().add("id", d.transformId())
			.add("revision", d.transformRevision())
			.add("settingsSha256", d.transformSettingsSha256());
		return new Fields().add("container", container.build())
			.add("reader", codec(request.reader(), true, codecs))
			.add("writer", codec(request.writer(), false, codecs))
			.add("transform", transform.build()).build();
	}

	private Fields event(String name) {
		sequence = Math.incrementExact(sequence);
		return new Fields().add("schemaVersion", 1).add("runId", id.toString())
			.add("seq", sequence).add("event", name);
	}

	private void send(Fields fields) throws IOException {
		broken = true;
		session.accept(fields.build());
		broken = false;
	}

	String start(
		ExtractionRequest<?, ?> request, ExtractionOptions codecs
	) throws IOException {
		var d = request.declared();
		var declared = new Fields().add("resourceId", d.resourceId()).add("release", d.release())
			.add("sourceRef", d.sourceRef()).add("rightsRef", d.rightsRef())
			.add("transformId", d.transformId()).add("transformRevision", d.transformRevision())
			.add("transformSettingsSha256", d.transformSettingsSha256())
			.add("softwareRevision", d.softwareRevision());
		var module = Extraction.class.getModule().getDescriptor();
		String version = module == null ? null : module.rawVersion().orElse(null);
		if(version == null) version = Extraction.class.getPackage().getImplementationVersion();
		var runtime = new Fields().add("javaVersion", Runtime.version().toString())
			.add("interchangeVersion", version);
		var settings = settings(request, codecs);
		String config = hash(settings);
		send(event("start").add("startedAt", clock.instant().toString()).add("mode", request.mode())
			.add("declared", declared.build()).add("runtime", runtime.build())
			.add("settings", settings).add("configSha256", config));
		return config;
	}

	void source(ExtractionBytes.Source source) throws IOException {
		send(event("source").add("inputBytes", source.initial().size())
			.add("inputSha256", source.sha256()));
	}

	void payload(long payload, ResourceLocation location) throws IOException {
		if(!records) return;
		var steps = location.steps().stream().<JsonValue>map(step -> new Fields()
			.add("layer", step.layer().name().toLowerCase(Locale.ROOT))
			.add("position", step.position() == 0 ? null : step.position()).build()).toList();
		send(event("payload").add("payload", payload).add("steps", new ArrayValue(steps)));
	}

	void record(long payload, long input, Long first, long count) throws IOException {
		if(!records) return;
		send(event("record").add("payload", payload).add("input", input)
			.add("firstOutput", first).add("outputCount", count));
	}

	private Fields terminal(String name, ExtractionRun<?, ?> run) {
		var totals = new Fields().add("payloads", run.payloads).add("decoded", run.decoded)
			.add("completed", run.completed).add("filtered", run.filtered)
			.add("accepted", run.accepted);
		return event(name).add("endedAt", clock.instant().toString()).add("totals", totals.build());
	}

	void success(ExtractionRun<?, ?> run, ExtractionSummary result) throws IOException {
		send(terminal("success", run).add("outputBytes", result.outputBytes())
			.add("outputSha256", result.outputSha256()));
		session.finish();
	}

	void failure(ExtractionRun<?, ?> run, Throwable error) {
		if(broken) return;
		try {
			String reason = switch(error) {
				case RecordFormatException format -> format.reason().name();
				case ExtractionBytes.SourceChanged changed -> "SOURCE_CHANGED";
				case IOException io -> "IO";
				default -> "RUNTIME";
			};
			var position = new Fields().add("payload", run.activePayload)
				.add("input", run.inputPosition(error)).add("attemptedOutput", run.attempted)
				.add("firstOutput", run.firstOutput()).add("outputCount", run.outputCount());
			send(terminal("failure", run).add("stage", run.stage).add("reason", reason)
				.add("position", records ? position.build() : null));
			session.finish();
		} catch(IOException | RuntimeException | Error secondary) {
			if(error != secondary) error.addSuppressed(secondary);
		}
	}

	@Override
	public void close() throws IOException {
		session.close();
	}
}
