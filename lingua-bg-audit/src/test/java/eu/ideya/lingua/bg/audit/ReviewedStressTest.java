package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.CollectionFixture.json;
import static eu.ideya.lingua.bg.audit.StressCoverage.count;
import static eu.ideya.lingua.bg.audit.StressFixture.A;
import static eu.ideya.lingua.bg.audit.StressFixture.B;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonPrimitive;
import eu.ideya.lingua.bg.audit.StressCoverage.Summary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReviewedStressTest {
	@TempDir Path work;
	CollectionFixture fixture;
	Path root;

	@BeforeEach
	void setup() throws Exception {
		root = work.resolve("tree");
		fixture = new CollectionFixture(root);
	}

	void fails(String code) {
		var error = assertThrows(StressException.class, () -> count(fixture.load(), root));
		assertEquals(code, error.code());
		assertNull(error.getCause());
		assertEquals(0, error.getSuppressed().length);
	}

	@Test
	void beforeAccess() throws Exception {
		fixture.form("a", A, false);
		var b = fixture.form("b", B, true);
		Files.delete(root.resolve("a.private"));
		var profile = fixture.metadata(b, "profile");
		Files.writeString(root.resolve("bprofile"), "{}");
		fails("BINDING_MISMATCH");
		var field = profile.getAsJsonArray("fields").get(0).getAsJsonObject();
		field.getAsJsonArray("path").set(0, new JsonPrimitive("raw"));
		fixture.pin(b, "profile", profile);
		fails("BINDING_MISMATCH");
		field.getAsJsonArray("path").set(0, new JsonPrimitive("word"));
		profile.getAsJsonObject("input").addProperty("format", "jsonl");
		fixture.pin(b, "profile", profile);
		fails("BINDING_MISMATCH");
		profile.getAsJsonObject("input").addProperty("format", "hunspell-dic");
		fixture.pin(b, "profile", profile);
		b.addProperty("language", "en");
		fails("BINDING_MISMATCH");
		b.addProperty("language", "bg");
		var review = fixture.metadata(b, "manifest");
		review.getAsJsonObject("rights").addProperty("status", "unresolved");
		fixture.pin(b, "manifest", review);
		fails("REVIEW_REQUIRED");
		review.getAsJsonObject("rights").addProperty("status", "reviewed");
		review.getAsJsonObject("permissions").addProperty("transform", false);
		fixture.pin(b, "manifest", review);
		fails("PERMISSION_DENIED");
		review.getAsJsonObject("permissions").addProperty("transform", true);
		review.getAsJsonObject("scope").getAsJsonArray("allowedFields").remove(3);
		fixture.pin(b, "manifest", review);
		fails("FIELD_FORBIDDEN");
	}

	@Test
	void targets() throws Exception {
		var entry = fixture.add("a", A);
		SourceVerification.verify(fixture.load(), root, work.resolve("run"));
		fails("BINDING_MISMATCH");
		entry.getAsJsonArray("fields").add("form");
		var profile = fixture.metadata(entry, "profile");
		profile.getAsJsonArray("fields").add(json("{\"target\":\"form\",\"line\":true}"));
		fixture.pin(entry, "profile", profile);
		fails("BINDING_MISMATCH");
	}

	@Test
	void pinnedSettings() throws Exception {
		var data = "\ufeff1\nдом".getBytes(UTF_8);
		var entry = fixture.form("b", StressInputTest.nested(data, data), true);
		var profile = fixture.metadata(entry, "profile");
		profile.add("container", json("""
			{"outer":"ZIP","members":["data.tar","bg.dic"]}
			"""));
		fixture.pin(entry, "profile", profile);
		fails("RECORD_FAILED");
		var input = profile.getAsJsonObject("input");
		input.addProperty("stripInitialBom", true);
		fixture.pin(entry, "profile", profile);
		assertEquals(new Summary(2, 4, 0, 2, 0, 2, 0, 0, 0, 0, 0), count(fixture.load(), root));
		input.addProperty("maxRecordBytes", 5);
		fixture.pin(entry, "profile", profile);
		fails("RECORD_FAILED");
		profile.getAsJsonObject("container").addProperty("maxEntries", 1);
		fixture.pin(entry, "profile", profile);
		fails("SELECTION_FAILED");
	}

	@Test
	void relocateAndReplay() throws Exception {
		fixture.forms();
		var copy = Files.createDirectory(work.resolve("copy"));
		try (var paths = Files.list(root)) {
			for (var p : paths.toList()) Files.copy(p, copy.resolve(p.getFileName()));
		}
		Files.write(copy.resolve("ignored"), new byte[] {-1});
		var side = fixture.load();
		var expected = new Summary(2, 12, 8, 3, 0, 1, 0, 0, 0, 0, 0);
		assertEquals(expected, count(side, copy));
		assertEquals(expected, count(side, root));
		try (var paths = Files.walk(work)) {
			assertEquals(16, paths.count());
		}
		var file = root.resolve("dic.private");
		var bytes = Files.readAllBytes(file);
		bytes[bytes.length - 22 - 46 - 4 + 16] ^= 1;
		Files.write(file, bytes);
		fails("DIGEST_MISMATCH");
	}

	@Test
	void finalDigestDespiteSameStamp() throws Exception {
		fixture.form("a", A, false);
		var side = fixture.load();
		var id = UUID.randomUUID();
		var reviews = new ReviewBindings(id, root);
		reviews.preflightForms(side);
		var file = ArtifactPass.measure(id, reviews, side.inputs().getFirst());
		Files.write(file.path(), new byte[A.length]);
		Files.setLastModifiedTime(file.path(), file.stamp().modified());
		file.stable(id);
		var error = assertThrows(VerificationException.class, () ->
			StressCoverage.recheck(id, reviews, side, List.of(file))
		);
		assertEquals("DIGEST_MISMATCH", error.code());
	}

	@Test
	void allDigestsBeforeDecoding() throws Exception {
		fixture.form("a", new byte[] {-1}, false);
		fixture.form("b", B, false);
		Files.write(root.resolve("b.private"), A);
		fails("DIGEST_MISMATCH");
	}
}
