package eu.ideya.lingua.bg.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FeatureBindingsTest {
	@TempDir Path work;

	@Test
	void pins() throws Exception {
		var fixture = new CollectionFixture(work.resolve("tree"));
		fixture.features();
		var id = UUID.randomUUID();
		var reviews = new ReviewBindings(id, fixture.root);
		for (var input : fixture.load().inputs()) {
			assertEquals("lines", reviews.mapping(input).id());
			ArtifactPass.measure(id, reviews, input);
		}
	}

	private void check(CollectionFixture fixture) throws Exception {
		var reviews = new ReviewBindings(UUID.randomUUID(), fixture.root);
		reviews.preflight(fixture.load(), ReviewBindings.Use.PROFILE);
	}

	private void refused(CollectionFixture fixture) {
		var error = assertThrows(VerificationException.class, () -> check(fixture));
		assertEquals("BINDING_MISMATCH", error.code());
	}

	@Test
	void mapping() throws Exception {
		var f = new CollectionFixture(work.resolve("tree"));
		var entry = f.features("a", new byte[0], false, "form", "tag");
		Files.delete(f.root.resolve("a.private"));
		check(f);
		entry.addProperty("language", "en");
		refused(f);
		entry.addProperty("language", "bg");
		var profile = f.metadata(entry, "profile");
		var input = profile.getAsJsonObject("input");
		input.remove("maxFields");
		refusedAfterPin(f, entry, profile);
		input.addProperty("maxFields", 3);
		refusedAfterPin(f, entry, profile);
		input.addProperty("maxFields", 2);
		var fields = profile.getAsJsonArray("fields");
		fields.get(0).getAsJsonObject().addProperty("column", "tag");
		refusedAfterPin(f, entry, profile);
		input.addProperty("header", false);
		for (var field : fields) {
			field.getAsJsonObject().remove("column");
			field.getAsJsonObject().addProperty("index", 1);
		}
		refusedAfterPin(f, entry, profile);
		fields.get(0).getAsJsonObject().addProperty("index", 2);
		f.pin(entry, "profile", profile);
		check(f);
		var names = entry.getAsJsonArray("fields");
		names.set(1, names.set(0, names.get(1)));
		refused(f);
	}

	private void refusedAfterPin(
		CollectionFixture f, JsonObject entry, JsonObject profile
	) throws Exception {
		f.pin(entry, "profile", profile);
		refused(f);
	}

	@Test
	void targetsAndFormats() throws Exception {
		for (var name : List.of("notation", "scale", "Form", "unknown", "lemma")) {
			var f = new CollectionFixture(work.resolve(name));
			if (name.equals("lemma")) f.features("a", new byte[0], true, name);
			else f.features("a", new byte[0], true, "form", name);
			refused(f);
		}
		for (var format : List.of("xml", "json", "conllu")) {
			var f = new CollectionFixture(work.resolve(format));
			f.projection("a", new byte[0], "{\"format\":\"" + format + "\"}", """
				{"target":"form","path":["private"]}
				""");
			refused(f);
		}
	}

	@Test
	void laterDenial() throws Exception {
		var f = new CollectionFixture(work.resolve("tree"));
		f.features();
		check(f);
		Files.delete(f.root.resolve("rows.private"));
		var entry = f.collection.getAsJsonArray("inputs").get(1).getAsJsonObject();
		var review = f.metadata(entry, "manifest");
		var operations = review.getAsJsonObject("scope").getAsJsonObject("operationFields");
		for (var op : List.of("transform", "process")) {
			operations.add(op, CollectionFixture.json("{\"a\":[\"form\"]}").get("a"));
			f.pin(entry, "manifest", review);
			var error = assertThrows(VerificationException.class, () -> check(f));
			assertEquals("FIELD_FORBIDDEN", error.code());
			operations.remove(op);
		}
	}
}
