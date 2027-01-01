package eu.ideya.lingua.bg.audit;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;

final class CollectionFixture {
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
