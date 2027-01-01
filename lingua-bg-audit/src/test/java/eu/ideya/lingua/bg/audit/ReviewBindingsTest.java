package eu.ideya.lingua.bg.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import eu.ideya.lingua.bg.interchange.ContainerOptions;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReviewBindingsTest {
	@TempDir Path work;
	CollectionFixture fixture;
	JsonObject last;
	ReviewBindings reviews;

	@BeforeEach
	void setup() throws Exception {
		fixture = new CollectionFixture(work.resolve("side"));
		fixture.add("first", new byte[0]);
		last = fixture.add("last", new byte[0]);
		Files.delete(fixture.root.resolve("first.private"));
		reviews = new ReviewBindings(UUID.randomUUID(), fixture.root);
	}

	void refused(String code) {
		var run = work.resolve("run");
		var failure = assertThrows(VerificationException.class, () ->
			SourceVerification.verify(fixture.load(), fixture.root, run)
		);
		assertEquals(code, failure.code());
		assertFalse(Files.exists(run));
	}

	@Test
	void paths() throws Exception {
		var file = fixture.root.resolve("lastmanifest");
		var copy = Files.move(file, work.resolve("metadata"));
		refused("INPUT_IO");
		Files.createDirectory(file);
		refused("INPUT_IO");
		Files.delete(file);
		Files.createSymbolicLink(file, copy);
		refused("INPUT_IO");
		Files.delete(file);
		Files.createSymbolicLink(file, work);
		last.getAsJsonObject("manifest").addProperty("path", "lastmanifest/metadata");
		refused("INPUT_IO");
		assertThrows(VerificationException.class, () ->
			new ReviewBindings(UUID.randomUUID(), file)
		);
		Files.delete(copy);
	}

	@Test
	void independentReleases() throws Exception {
		var review = fixture.metadata(last, "manifest");
		review.getAsJsonObject("source").addProperty("release", "2");
		review.getAsJsonObject("rights").addProperty("credit", "private credit");
		fixture.pin(last, "manifest", review);
		refused("SOURCE_MISMATCH");
		last.getAsJsonObject("source").addProperty("release", "2");
		refused("BINDING_MISMATCH");
		var profile = fixture.metadata(last, "profile");
		profile.getAsJsonObject("resource").addProperty("release", "2");
		fixture.pin(last, "profile", profile);
		reviews.preflight(fixture.load());
		Files.copy(fixture.root.resolve("firstmanifest"), fixture.root.resolve("swap"));
		last.getAsJsonObject("manifest").addProperty("path", "swap");
		refused("BINDING_MISMATCH");
	}

	@Test
	void profile() throws Exception {
		var input = fixture.load().inputs().getLast();
		assertEquals(ContainerOptions.DEFAULT, reviews.mapping(input).options());
		var original = fixture.metadata(last, "profile");
		for (String key : List.of("rightsRef", "release", "id")) {
			var bad = original.deepCopy();
			bad.getAsJsonObject("resource").addProperty(key, "other");
			fixture.pin(last, "profile", bad);
			refused("BINDING_MISMATCH");
		}
		var changed = original.deepCopy();
		changed.getAsJsonArray("fields").get(0).getAsJsonObject().addProperty("target", "upos");
		fixture.pin(last, "profile", changed);
		refused("BINDING_MISMATCH");
		original.add("container", CollectionFixture.json("""
			{"outer":"ZIP","maxDepth":2,"members":["private"],"maxEntries":3,"maxBytes":7}
			"""));
		fixture.pin(last, "profile", original);
		reviews.preflight(fixture.load());
		var expected = new ContainerOptions(ContainerOptions.Mode.ZIP, 2, 3, 7, List.of("private"));
		assertEquals(expected, reviews.mapping(fixture.load().inputs().getLast()).options());
		Files.writeString(fixture.root.resolve("lastprofile"), "{}");
		refused("BINDING_MISMATCH");
	}

	@Test
	void laterDenial() throws Exception {
		var original = fixture.metadata(last, "manifest");
		for (String op : List.of("process", "trace", "retain")) {
			var review = original.deepCopy();
			review.getAsJsonObject("permissions").addProperty(op, false);
			fixture.pin(last, "manifest", review);
			refused("PERMISSION_DENIED");
		}
		var unresolved = original.deepCopy();
		unresolved.getAsJsonObject("rights").addProperty("status", "unresolved");
		fixture.pin(last, "manifest", unresolved);
		refused("REVIEW_REQUIRED");
		var layer = original.deepCopy();
		layer.getAsJsonObject("source").addProperty("layerStatus", "unresolved");
		fixture.pin(last, "manifest", layer);
		refused("LAYER_UNRESOLVED");
		fixture.pin(last, "manifest", original);
		last.addProperty("language", "en");
		refused("LANGUAGE_FORBIDDEN");
		last.addProperty("language", "bg");
		original.getAsJsonObject("scope").getAsJsonObject("operationFields")
			.getAsJsonArray("retain").set(0, new JsonPrimitive("upos"));
		fixture.pin(last, "manifest", original);
		refused("FIELD_FORBIDDEN");
	}
}
