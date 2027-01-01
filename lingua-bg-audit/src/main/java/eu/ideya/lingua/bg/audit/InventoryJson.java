package eu.ideya.lingua.bg.audit;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.stream.JsonWriter;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Input;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Original;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Pair;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Result;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.util.List;

/** Both API and CLI measure the same versioned UTF-8 bytes before publication. */
final class InventoryJson {
	private final JsonWriter out;

	private InventoryJson(JsonWriter out) {
		this.out = out;
	}

	static void encode(Result result, long limit, OutputStream sink) throws IOException {
		var bounded = new OutputStream() {
			long bytes;

			@Override
			public void write(int b) throws IOException {
				bytes = Comparison.charge(bytes, 1, limit);
				sink.write(b);
			}

			@Override
			public void write(byte[] b, int offset, int length) throws IOException {
				bytes = Comparison.charge(bytes, length, limit);
				sink.write(b, offset, length);
			}
		};
		try (var writer = new JsonWriter(new OutputStreamWriter(bounded, UTF_8))) {
			new InventoryJson(writer).result(result);
		}
		bounded.write('\n');
	}

	private void result(Result r) throws IOException {
		out.beginObject().name("schemaVersion").value(1);
		out.name("collectionId").value(r.collectionId());
		out.name("inputs").beginArray();
		for (var input : r.inputs()) input(input);
		out.endArray().name("families").beginArray();
		for (var family : r.families()) {
			out.beginObject().name("familyId").value(family.familyId());
			strings("members", family.members());
			out.name("sizes").beginArray();
			for (var size : family.sizes()) {
				out.beginObject().name("role").value(size.role());
				out.name("rule").value(size.rule().name());
				out.name("size").value(size.size()).endObject();
			}
			out.endArray().endObject();
		}
		out.endArray().name("knownFamilies").value(r.knownFamilies());
		out.name("unresolvedInputs").value(r.unresolvedInputs());
		pairs("sourcePairs", r.sourcePairs());
		pairs("familyPairs", r.familyPairs());
		out.name("diagnostics").beginArray();
		for (var d : r.diagnostics()) {
			out.beginObject().name("role").value(d.role());
			out.name("category").value(d.category().name());
			out.name("groups").value(d.groups());
			if (d.examples() != null) {
				out.name("examples").beginArray();
				for (var example : d.examples()) {
					out.beginObject();
					original("first", example.first());
					original("second", example.second());
					out.endObject();
				}
				out.endArray();
			}
			out.endObject();
		}
		out.endArray().endObject();
	}

	private void strings(String name, List<String> values) throws IOException {
		out.name(name).beginArray();
		for (var value : values) out.value(value);
		out.endArray();
	}

	private void original(String name, Original original) throws IOException {
		out.name(name).beginObject().name("value").value(original.value());
		strings("inputs", original.inputs());
		out.endObject();
	}

	private void input(Input input) throws IOException {
		out.beginObject().name("inputId").value(input.inputId());
		var source = input.source();
		out.name("source").beginObject().name("id").value(source.id());
		out.name("release").value(source.release());
		out.name("distribution").value(source.distribution());
		out.name("artifactSha256").value(source.artifactSha256());
		out.name("layer").beginObject().name("id").value(source.layer().id());
		out.name("status").value(source.layer().status().name()).endObject().endObject();
		out.name("familyId").value(input.familyId());
		out.name("credit").value(input.credit());
		strings("notices", input.notices());
		out.name("introducesFamily").value(input.introducesFamily());
		out.name("headers").value(input.headers());
		out.name("roles").beginArray();
		for (var role : input.roles()) {
			out.beginObject().name("role").value(role.role());
			var c = role.counts();
			out.name("counts").beginObject().name("marked").value(c.marked());
			out.name("unmarked").value(c.unmarked());
			out.name("multiple").value(c.multiple());
			out.name("layout").value(c.layout());
			out.name("phrases").value(c.phrases());
			out.name("standaloneGraveI").value(c.standaloneGraveI());
			out.name("malformed").value(c.malformed());
			out.name("other").value(c.other()).endObject();
			out.name("rules").beginArray();
			for (var rule : role.rules()) {
				out.beginObject().name("rule").value(rule.rule().name());
				out.name("size").value(rule.size());
				out.name("addedKeys").value(rule.addedKeys()).endObject();
			}
			out.endArray().endObject();
		}
		out.endArray().endObject();
	}

	private void pairs(String name, List<Pair> rows) throws IOException {
		out.name(name).beginArray();
		for (var pair : rows) {
			out.beginObject().name("left").value(pair.left());
			out.name("right").value(pair.right());
			out.name("role").value(pair.role());
			out.name("rule").value(pair.rule().name());
			out.name("reason").value(pair.reason() == null ? null : pair.reason().name());
			out.name("metrics");
			var m = pair.metrics();
			if (m == null) out.nullValue();
			else {
				out.beginObject().name("leftSize").value(m.leftSize());
				out.name("rightSize").value(m.rightSize());
				out.name("intersection").value(m.intersection());
				out.name("union").value(m.union());
				out.name("leftOnly").value(m.leftOnly());
				out.name("rightOnly").value(m.rightOnly());
				out.name("jaccard");
				if (m.jaccard() == null) out.nullValue();
				else {
					out.beginObject().name("numerator").value(m.jaccard().numerator());
					out.name("denominator").value(m.jaccard().denominator()).endObject();
				}
				out.endObject();
			}
			out.endObject();
		}
		out.endArray();
	}
}
