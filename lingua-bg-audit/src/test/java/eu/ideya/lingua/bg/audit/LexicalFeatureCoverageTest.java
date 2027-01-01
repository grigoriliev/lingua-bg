package eu.ideya.lingua.bg.audit;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.audit.LexicalFeatureCoverage.Failure;
import eu.ideya.lingua.bg.audit.LexicalFeatureCoverage.Progress;
import eu.ideya.lingua.bg.audit.LexicalFeatureCoverage.Result;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LexicalFeatureCoverageTest {
	@TempDir Path work;

	@Test
	void indicesAndRepeatedSelections() throws Exception {
		var f = fixture();
		var entry = f.features("a", "N\tград".getBytes(UTF_8), false, "form", "pos");
		var profile = f.metadata(entry, "profile");
		profile.getAsJsonObject("input").remove("header");
		int index = 2;
		for (var field : profile.getAsJsonArray("fields")) {
			field.getAsJsonObject().remove("column");
			field.getAsJsonObject().addProperty("index", index--);
		}
		f.pin(entry, "profile", profile);
		var xml = """
			<words><entry><lemma>книга</lemma><form>книга</form><form>книга</form><form/>
			<sense>a</sense><sense>b</sense><sense>c</sense></entry><entry/></words>
			""";
		f.features("b", xml.getBytes(UTF_8), true, "lemma", "form", "sense");
		f.features("c", "form\ttag".getBytes(UTF_8), false, "form", "tag");
		var results = profile(f).inputs();
		assertEquals(new Progress(1, 1, 1, 0, 1), results.getFirst().progress());
		assertEquals(1, results.getFirst().features().get("stress").missing());
		var words = results.get(1);
		assertEquals(2, words.units().entry());
		assertEquals(2, words.units().form());
		assertEquals(1, words.blanks().form());
		assertEquals(1, words.units().lemma());
		assertEquals(1, words.units().spelling());
		assertEquals(1, words.features().get("sense").observed());
		assertEquals(1, words.features().get("sense").missing());
		assertEquals(0, results.getLast().features().get("tag").eligible());
	}


	private CollectionFixture fixture() throws Exception {
		return new CollectionFixture(Files.createTempDirectory(work, "test").resolve("root"));
	}

	private Result profile(CollectionFixture f) throws Exception {
		return LexicalFeatureCoverage.profile(f.load(), f.root);
	}

	private void fails(CollectionFixture f, String code, Progress progress) {
		var error = assertThrows(Failure.class, () -> profile(f));
		assertEquals(code, error.code());
		assertEquals(progress, error.progress());
		assertNull(error.getCause());
		assertEquals(0, error.getSuppressed().length);
	}

	@Test
	void rows() throws Exception {
		var prefix = "form\ttag\nprivate\tx\n";
		var read = new Progress(1, 2, 2, 1, 1);
		var broken = (prefix + "x\ty\nmore\tprivate\n").getBytes(UTF_8);
		broken[prefix.length()] = -1;
		var f = fixture();
		f.features("a", broken, false, "form", "tag");
		fails(f, "RECORD_FAILED", read);
		for (var suffix : List.of("short", "wide\tx\t")) {
			var bad = fixture();
			bad.features("a", (prefix + suffix).getBytes(UTF_8), false, "form", "tag");
			var expected = suffix.equals("short") ? new Progress(1, 3, 2, 1, 1) : read;
			fails(bad, "RECORD_FAILED", expected);
		}
		for (var header : List.of("", "form", "form\tform", "form\ttag\t")) {
			var bad = fixture();
			bad.features("a", header.getBytes(UTF_8), false, "form", "tag");
			long decoded = header.equals("form") || header.equals("form\tform") ? 1 : 0;
			fails(bad, "RECORD_FAILED", new Progress(1, decoded, 0, 0, 0));
		}
	}

	@Test
	void lateFailure() throws Exception {
		var f = fixture();
		f.features();
		var bad = "<words><entry><form>private</form></entry><bad></words>";
		f.features("later", bad.getBytes(UTF_8), true, "form");
		fails(f, "RECORD_FAILED", new Progress(1, 1, 1, 0, 1));
		Files.writeString(f.root.resolve("rows.private"), "changed");
		fails(f, "DIGEST_MISMATCH", null);
		Files.delete(f.root.resolve("rows.private"));
		var entry = f.collection.getAsJsonArray("inputs").get(1).getAsJsonObject();
		var review = f.metadata(entry, "manifest");
		review.getAsJsonObject("scope").getAsJsonObject("operationFields")
			.add("transform", CollectionFixture.json("{\"a\":[\"form\"]}").get("a"));
		f.pin(entry, "manifest", review);
		fails(f, "FIELD_FORBIDDEN", null);
		try (var files = Files.list(f.root)) {
			assertEquals(8, files.count());
		}
	}

	@Test
	void limit() throws Exception {
		var f = fixture();
		var data = new StringBuilder("form\n");
		for (int i = 0; i <= 100000; i++) data.append(i).append('\n');
		f.features("a", data.toString().getBytes(UTF_8), false, "form");
		fails(f, "LIMIT", new Progress(1, 100002, 100001, 1, 100000));
	}

	@Test
	void archive() throws Exception {
		var f = fixture();
		var bytes = StressInputTest.nested(
			"form\tpos\nград\tN".getBytes(UTF_8), "pos\tform\nN\tград".getBytes(UTF_8)
		);
		var entry = f.features("a", bytes, false, "form", "pos");
		fails(f, "SELECTION_FAILED", null);
		var profile = f.metadata(entry, "profile");
		profile.add("container", CollectionFixture.json("""
			{"members":["data.tar","missing"]}
			"""));
		f.pin(entry, "profile", profile);
		fails(f, "SELECTION_FAILED", new Progress(0, 0, 0, 0, 0));
		profile.add("container", CollectionFixture.json("""
			{"members":["data.tar","bg.dic"]}
			"""));
		f.pin(entry, "profile", profile);
		var input = profile(f).inputs().getFirst();
		assertEquals(new Progress(2, 4, 4, 2, 2), input.progress());
		assertEquals(1, input.units().spelling());
		assertEquals(2, input.units().form());
	}

	@Test
	void skippedBytes() throws Exception {
		var bytes = StressFixture.zip("rows", "form\nград".getBytes(UTF_8));
		for (boolean corrupt : List.of(false, true)) {
			var f = fixture();
			var entry = f.features("a", bytes, false, "form");
			var profile = f.metadata(entry, "profile");
			profile.add("container", CollectionFixture.json("{\"members\":[\"rows\"]}"));
			f.pin(entry, "profile", profile);
			if (corrupt) {
				fails(f, "SELECTION_FAILED", new Progress(1, 2, 2, 1, 1));
			} else {
				profile(f);
				bytes[bytes.length - 22 - 46 - 4 + 16] ^= 1;
				Files.write(f.root.resolve("a.private"), bytes);
				fails(f, "DIGEST_MISMATCH", null);
			}
		}
	}

	@Test
	void independent() throws Exception {
		var f = fixture();
		f.features();
		var copy = Files.createDirectory(work.resolve("copy"));
		try (var paths = Files.list(f.root)) {
			for (var path : paths.toList()) Files.copy(path, copy.resolve(path.getFileName()));
		}
		var collection = f.load();
		try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
			var other = pool.submit(() -> LexicalFeatureCoverage.profile(collection, copy));
			var result = LexicalFeatureCoverage.profile(collection, f.root);
			assertEquals(result, other.get());
			var first = result.inputs().getFirst();
			assertEquals(new Progress(1, 3, 3, 1, 2), first.progress());
			assertEquals(2, first.units().analysis());
			assertEquals(1, first.units().spelling());
			assertEquals(2, first.features().get("pos").observed());
			assertEquals(2, result.inputs().getLast().units().form());
			assertThrows(UnsupportedOperationException.class, result.inputs()::clear);
			assertThrows(UnsupportedOperationException.class, first.features()::clear);
		}
		var id = UUID.randomUUID();
		var reviews = new ReviewBindings(id, f.root);
		reviews.preflight(collection, ReviewBindings.Use.PROFILE);
		var files = new ArrayList<ArtifactPass>();
		for (var input : collection.inputs()) files.add(ArtifactPass.measure(id, reviews, input));
		var file = files.getLast();
		Files.write(file.path(), new byte[(int) file.stamp().size()]);
		Files.setLastModifiedTime(file.path(), file.stamp().modified());
		file.stable(id);
		var error = assertThrows(VerificationException.class, () ->
			StressCoverage.recheck(id, reviews, collection, files)
		);
		assertEquals("DIGEST_MISMATCH", error.code());
	}
}
