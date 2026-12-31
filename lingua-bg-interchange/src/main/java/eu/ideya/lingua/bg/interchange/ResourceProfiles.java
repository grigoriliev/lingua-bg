package eu.ideya.lingua.bg.interchange;

import eu.ideya.lingua.bg.interchange.ExtractionReport.Fields;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Codec;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import eu.ideya.lingua.bg.interchange.JsonValue.ArrayValue;
import eu.ideya.lingua.bg.interchange.JsonValue.NumberValue;
import eu.ideya.lingua.bg.interchange.JsonValue.ObjectValue;
import eu.ideya.lingua.bg.interchange.JsonValue.StringValue;
import java.io.IOException;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Supplier;

/** Run a validated profile with fresh state per call and per selected payload. */
public final class ResourceProfiles {
	private ResourceProfiles() {}

	/** Run with SUMMARY reporting and no software revision. See the explicit mode overload. */
	public static ExtractionSummary run(
		ResourceProfile profile, ResourceSource source, OutputStream data, OutputStream report
	) throws IOException {
		return run(profile, source, data, report, Mode.SUMMARY, null);
	}

	/**
	 * Project a stable source to JSON Lines and a separate version 1 extraction report.
	 * Supply independent destinations, including through wrappers. Neither is flushed or
	 * closed. Check both closes and discard partial results on failure. RECORDS reveals
	 * positions. The optional software revision follows the extraction label syntax.
	 * The transform settings digest covers schema version, effective header and ordered
	 * fields. Resource labels and software revision are separate declarations.
	 *
	 * @throws IllegalArgumentException for identical destinations or invalid software labels
	 * @throws ProfileMappingException for an invalid header or unresolved selection
	 * @throws IOException for other processing or reporting failures
	 */
	public static ExtractionSummary run(
		ResourceProfile profile,
		ResourceSource source,
		OutputStream data,
		OutputStream report,
		Mode mode,
		String softwareRevision
	) throws IOException {
		var d = profile.declared;
		var declared = new ExtractionDeclaration(
			d.resourceId(),
			d.release(),
			d.sourceRef(),
			d.rightsRef(),
			d.transformId(),
			d.transformRevision(),
			d.transformSettingsSha256(),
			softwareRevision
		);
		var run = new Run(profile, source, data, report, mode, declared);
		return switch(profile.format) {
			case "hunspell-dic" -> run.execute(HunspellFormats.DIC, () -> run::dictionary);
			case "hunspell-aff" -> run.execute(HunspellFormats.AFF, () -> run::affix);
			case "conllu" -> run.execute(ConlluFormats.CONLLU, () -> run::sentence);
			case "ttl" -> run.rdf(RdfFormats.TTL);
			case "nt" -> run.rdf(RdfFormats.NT);
			case "nq" -> run.rdf(RdfFormats.NQ);
			case "xml" -> run.execute(XmlFormats.XML, () -> run::xml);
			case "text" -> run.execute(TextFormats.TEXT, () -> run::line);
			case "csv" -> run.execute(TextFormats.CSV, () -> new Rows(profile));
			case "tsv" -> run.execute(TextFormats.TSV, () -> new Rows(profile));
			case "json" -> run.execute(JsonFormats.JSON, () -> run::json);
			case "jsonl" -> run.execute(JsonFormats.JSONL, () -> run::json);
			default -> throw new AssertionError();
		};
	}

	private record Run(
		ResourceProfile profile,
		ResourceSource source,
		OutputStream data,
		OutputStream report,
		Mode mode,
		ExtractionDeclaration declared
	) {
		<I> ExtractionSummary execute(
			ResourceFormat<I> format, Supplier<PayloadTransform<I, JsonValue>> visits
		) throws IOException {
			var request = new ExtractionRequest<>(
				source,
				profile.container,
				new Codec<>(format, profile.text, profile.json),
				new Codec<>(JsonFormats.JSONL),
				declared,
				mode
			);
			var options = new ExtractionOptions(
				profile.xml, XmlFormatOptions.DEFAULT, profile.rdf, RdfFormatOptions.DEFAULT
			);
			return Extraction.runVisits(request, visits, data, report, options);
		}

		ExtractionSummary rdf(ResourceFormat<RdfStatement> format) throws IOException {
			return execute(format, new Supplier<PayloadTransform<RdfStatement, JsonValue>>() {
				private long visits;

				@Override
				public PayloadTransform<RdfStatement, JsonValue> get() {
					long ordinal = ++visits;
					return (st, emit) -> json(new Fields()
						.add("subject", term(st.subject(), ordinal))
						.add("predicate", term(st.predicate(), ordinal))
						.add("object", term(st.object(), ordinal))
						.add("graph", term(st.graph(), ordinal)).build(), emit);
				}
			});
		}

		private static ObjectValue term(RdfStatement.Term term, long ordinal) {
			if(term == null) return null;
			var fields = new Fields();
			switch(term) {
				case RdfStatement.Iri iri -> fields.add("kind", "iri").add("value", iri.value());
				case RdfStatement.Blank node ->
					fields.add("kind", "blank").add("value", node.label(ordinal));
				case RdfStatement.Literal lit -> {
					return fields.add("kind", "literal").add("value", lit.value())
						.add("language", lit.language()).add("datatype", lit.datatype().value())
						.build();
				}
			}
			return fields.add("language", null).add("datatype", null).build();
		}

		void line(String line, RecordConsumer<? super JsonValue> emit) throws IOException {
			var result = new LinkedHashMap<String, JsonValue>();
			var value = new StringValue(line);
			for(var field : profile.fields) result.put(field.target(), value);
			emit.accept(new ObjectValue(result));
		}

		private static final List<String> COLUMNS = List.of(
			"ID", "FORM", "LEMMA", "UPOS", "XPOS", "FEATS", "HEAD", "DEPREL", "DEPS", "MISC"
		);

		private static JsonValue annotation(ConlluRow row) {
			var fields = row.fields();
			var result = new LinkedHashMap<String, JsonValue>();
			for(int i = 0; i < fields.size(); i++) {
				result.put(COLUMNS.get(i), new StringValue(fields.get(i)));
			}
			return new ObjectValue(result);
		}

		void sentence(
			ConlluSentence sentence, RecordConsumer<? super JsonValue> emit
		) throws IOException {
			var view = new LinkedHashMap<String, JsonValue>();
			var comments = sentence.comments().stream().<JsonValue>map(StringValue::new);
			view.put("comments", new ArrayValue(comments.toList()));
			var rows = sentence.rows().stream().map(Run::annotation).toList();
			view.put("rows", new ArrayValue(rows));
			json(new ObjectValue(view), emit);
		}

		void dictionary(
			HunspellDicRecord record, RecordConsumer<? super JsonValue> emit
		) throws IOException {
			if(record instanceof HunspellDicRecord.Entry entry) {
				var view = new Fields().add("raw", entry.raw()).add("word", entry.word())
					.add("flags", entry.flags()).add("morphology", entry.morphology());
				json(view.build(), emit);
			}
		}

		void affix(
			HunspellAffRecord record, RecordConsumer<? super JsonValue> emit
		) throws IOException {
			var view = new Fields().add("raw", record.raw());
			String flag = null, cross = null, count = null;
			String strip = null, add = null, condition = null, morphology = null;
			switch(record) {
				case HunspellAffRecord.Directive d -> view.add("kind", "directive")
					.add("directive", d.directive()).add("arguments", d.arguments());
				case HunspellAffRecord.ClassHeader h -> {
					view.add("kind", "class").add("directive", h.directive())
						.add("arguments", h.arguments());
					flag = h.flag();
					cross = h.crossProduct();
					count = h.count();
				}
				case HunspellAffRecord.Rule r -> {
					view.add("kind", "rule").add("directive", r.directive())
						.add("arguments", r.arguments());
					flag = r.flag();
					strip = r.strip();
					add = r.add();
					condition = r.condition();
					morphology = r.morphology();
				}
				case HunspellAffRecord.Blank ignored -> { return; }
				case HunspellAffRecord.Comment ignored -> { return; }
			}
			view.add("flag", flag).add("crossProduct", cross).add("count", count)
				.add("strip", strip).add("add", add).add("condition", condition)
				.add("morphology", morphology);
			json(view.build(), emit);
		}

		void xml(XmlElement record, RecordConsumer<? super JsonValue> emit) throws IOException {
			var projection = new XmlProjection(record);
			var result = new LinkedHashMap<String, JsonValue>();
			for(var field : profile.fields) {
				result.put(field.target(), projection.select(field));
			}
			emit.accept(new ObjectValue(result));
		}

		void json(JsonValue record, RecordConsumer<? super JsonValue> emit) throws IOException {
			var result = new LinkedHashMap<String, JsonValue>();
			for(var field : profile.fields) {
				JsonValue value = record;
				for(var step : ((ArrayValue) field.value()).elements()) {
					if(step instanceof StringValue key && value instanceof ObjectValue object) {
						value = object.members().get(key.value());
						if(value == null) throw missing();
					} else if(step instanceof NumberValue n && value instanceof ArrayValue array) {
						int index = Integer.parseInt(n.token());
						if(index >= array.elements().size()) throw missing();
						value = array.elements().get(index);
					} else {
						throw missing();
					}
				}
				result.put(field.target(), value);
			}
			emit.accept(new ObjectValue(result));
		}
	}

	private static ProfileMappingException missing() {
		return new ProfileMappingException("Missing selection");
	}

	private static final class Rows implements PayloadTransform<DelimitedRow, JsonValue> {
		private final ResourceProfile profile;
		private final int[] indices;
		private boolean needsHeader;

		Rows(ResourceProfile profile) {
			this.profile = profile;
			indices = new int[profile.fields.size()];
			needsHeader = profile.header;
			if(!needsHeader) {
				for(int i = 0; i < indices.length; i++) {
					var index = (NumberValue) profile.fields.get(i).value();
					indices[i] = Integer.parseInt(index.token()) - 1;
				}
			}
		}

		private void header(List<String> cells) throws ProfileMappingException {
			var positions = new HashMap<String, Integer>();
			for(int i = 0; i < cells.size(); i++) {
				var name = cells.get(i);
				if(name.isEmpty() || positions.put(name, i) != null) {
					throw new ProfileMappingException("Invalid header");
				}
			}
			for(int i = 0; i < indices.length; i++) {
				var name = (StringValue) profile.fields.get(i).value();
				var position = positions.get(name.value());
				if(position == null) throw missing();
				indices[i] = position;
			}
			needsHeader = false;
		}

		@Override
		public void apply(
			DelimitedRow row, RecordConsumer<? super JsonValue> emit
		) throws IOException {
			var cells = row.fields();
			if(needsHeader) {
				header(cells);
				return;
			}
			var result = new LinkedHashMap<String, JsonValue>();
			for(int i = 0; i < indices.length; i++) {
				if(indices[i] >= cells.size()) throw missing();
				result.put(profile.fields.get(i).target(), new StringValue(cells.get(indices[i])));
			}
			emit.accept(new ObjectValue(result));
		}

		@Override
		public void end() throws ProfileMappingException {
			if(needsHeader) throw new ProfileMappingException("Missing header");
		}
	}
}
