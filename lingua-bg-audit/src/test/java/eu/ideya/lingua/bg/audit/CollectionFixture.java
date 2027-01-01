package eu.ideya.lingua.bg.audit;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

final class CollectionFixture {
	void authorize(JsonObject entry, String family) throws Exception {
		var m = metadata(entry, "manifest");
		m.getAsJsonObject("source").addProperty("family", family);
		var rights = m.getAsJsonObject("rights");
		rights.addProperty("credit", "Credit " + entry.get("id").getAsString());
		rights.getAsJsonArray("notices").add("Local use");
		var fields = m.getAsJsonObject("scope").getAsJsonObject("operationFields");
		for (var op : List.of("retain", "compare", "trace")) {
			m.getAsJsonObject("permissions").addProperty(op, true);
			fields.getAsJsonArray(op).add("form");
		}
		pin(entry, "manifest", m);
	}

	JsonObject words(String id, String text, String family) throws Exception {
		var entry = form(id, text.getBytes(UTF_8), false);
		authorize(entry, family);
		return entry;
	}

	void roadmap() throws Exception {
		var a = form("A", StressFixture.zip("words.txt", StressFixture.A), false);
		var profile = metadata(a, "profile");
		profile.add("container", json("{\"members\":[\"words.txt\"]}"));
		pin(a, "profile", profile);
		authorize(a, "first");
		authorize(form("B", StressFixture.zip("bg.dic", StressFixture.B), true), "second");
	}

	void editions() throws Exception {
		words("original", "град", "first");
		words("mirror", "град", "first");
		words("later", "град\nсело", "first");
		words("other", "село", "second");
	}

	void roles() throws Exception {
		var rows = "form\tpos\nград\tN\nград\tV";
		authorize(projection("rows", rows.getBytes(UTF_8), TSV, COLUMN), "first");
		var xml = "<words><entry><form>град</form><form>град</form>"
			+ "<lemma>село</lemma></entry></words>";
		var entry = features("xml", xml.getBytes(UTF_8), true, "lemma", "form", "tag");
		authorize(entry, "second");
		add("lemmas", "село".getBytes(UTF_8));
	}

	JsonObject features(String id, byte[] bytes, boolean xml, String... names) throws Exception {
		var entry = form(id, bytes, false);
		var profile = metadata(entry, "profile");
		var input = json(xml ? XML : TSV);
		if (!xml) input.addProperty("maxFields", names.length);
		profile.add("input", input);
		var fields = new JsonArray();
		var targets = new JsonArray();
		var review = metadata(entry, "manifest");
		var allowed = review.getAsJsonObject("scope").getAsJsonArray("allowedFields");
		for (var name : names) {
			targets.add(name);
			if (!allowed.contains(new JsonPrimitive(name))) allowed.add(name);
			var field = new JsonObject();
			field.addProperty("target", name);
			if (xml) {
				var texts = new JsonArray();
				texts.add(name);
				field.add("texts", texts);
			} else field.addProperty("column", name);
			fields.add(field);
		}
		entry.add("fields", targets);
		profile.add("fields", fields);
		pin(entry, "manifest", review);
		pin(entry, "profile", profile);
		return entry;
	}

	void features() throws Exception {
		var rows = "lemma\tform\tpos\ttag\nкоса\tкоса\tN\tN1\nкося\tкоса\tV\tV1\n";
		var xml = "<words><entry><form>вода́</form><form>град</form></entry></words>";
		features("rows", rows.getBytes(UTF_8), false, "lemma", "form", "pos", "tag");
		features("entries", xml.getBytes(UTF_8), true, "form", "tag");
	}

	JsonObject form(String id, byte[] bytes, boolean dictionary) throws Exception {
		var entry = add(id, bytes);
		entry.add("fields", json("{\"fields\":[\"form\"]}").get("fields"));
		var review = metadata(entry, "manifest");
		review.getAsJsonObject("scope").getAsJsonArray("allowedFields").add("form");
		for (String key : new String[] {"retain", "compare", "trace", "export"}) {
			review.getAsJsonObject("permissions").addProperty(key, false);
		}
		pin(entry, "manifest", review);
		var profile = metadata(entry, "profile");
		profile.add("fields", json(dictionary ? """
			{"fields":[{"target":"form","path":["word"]}]}
			""" : """
			{"fields":[{"target":"form","line":true}]}
			""").get("fields"));
		if (dictionary) {
			profile.getAsJsonObject("input").addProperty("format", "hunspell-dic");
			profile.add("container", json("{\"members\":[\"bg.dic\"]}"));
		}
		pin(entry, "profile", profile);
		return entry;
	}

	JsonObject projection(String id, byte[] bytes, String input, String field) throws Exception {
		var entry = form(id, bytes, false);
		var profile = metadata(entry, "profile");
		profile.add("input", json(input));
		profile.getAsJsonArray("fields").set(0, json(field));
		pin(entry, "profile", profile);
		return entry;
	}

	static final String TSV = """
		{"format":"tsv","header":true}
		""";
	static final String COLUMN = """
		{"target":"form","column":"form"}
		""";
	static final String XML = """
		{"format":"xml","recordPath":["words","entry"]}
		""";
	static final String TEXTS = """
		{"target":"form","texts":["form"]}
		""";

	void projections() throws Exception {
		var rows = "form\tpos\nкни́га\tN\nкни́га\tV\n";
		var entries = "<words><entry><form>вода́</form><form>град</form></entry><entry/></words>";
		projection("rows", rows.getBytes(UTF_8), TSV, COLUMN);
		projection("entries", entries.getBytes(UTF_8), XML, TEXTS);
	}

	void forms() throws Exception {
		form("text", StressFixture.A, false);
		form("dic", StressFixture.zip("bg.dic", StressFixture.B), true);
	}

	final Path root;
	final JsonObject collection = json("""
		{"schemaVersion":1,"id":"side","revision":"r1","toolRevision":"build","inputs":[]}
		""");

	CollectionFixture(Path root) throws Exception {
		this.root = Files.createDirectory(root);
	}

	static JsonObject json(String value) {
		return JsonParser.parseString(value).getAsJsonObject();
	}

	static String hash(byte[] bytes) throws Exception {
		return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
	}

	JsonObject add(String id, byte[] bytes) throws Exception {
		var m = json(SourceManifestTest.example("restricted"));
		var source = m.getAsJsonObject("source");
		source.addProperty("artifactSha256", hash(bytes));
		var entry = json("""
			{"language":"bg","fields":["lemma"],"encoding":"UTF-8"}
			""");
		entry.addProperty("id", id);
		entry.addProperty("artifact", id + ".private");
		Files.write(root.resolve(id + ".private"), bytes);
		var identity = new JsonObject();
		String[] keys = {"id", "release", "layer", "distribution", "artifactSha256"};
		for (String key : keys) {
			identity.add(key, source.get(key));
		}
		entry.add("source", identity);
		pin(entry, "manifest", m);
		pin(entry, "profile", json("""
			{"schemaVersion":1,"id":"lines","version":"1",
			 "resource":{"id":"demo-001","release":"1.0","rightsRef":"demo-review-001"},
			 "input":{"format":"text"},"fields":[{"target":"lemma","line":true}]}
			"""));
		collection.getAsJsonArray("inputs").add(entry);
		return entry;
	}

	JsonObject metadata(JsonObject entry, String key) throws Exception {
		return json(Files.readString(root.resolve(entry.get("id").getAsString() + key)));
	}

	void pin(JsonObject entry, String key, JsonObject data) throws Exception {
		String path = entry.get("id").getAsString() + key;
		var bytes = data.toString().getBytes(UTF_8);
		Files.write(root.resolve(path), bytes);
		var pin = new JsonObject();
		pin.addProperty("path", path);
		pin.addProperty("sha256", hash(bytes));
		entry.add(key, pin);
	}

	SourceCollection load() throws Exception {
		var bytes = collection.toString().getBytes(UTF_8);
		return SourceCollection.load(new ByteArrayInputStream(bytes));
	}
}
