package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.CollectionFixture.COLUMN;
import static eu.ideya.lingua.bg.audit.CollectionFixture.TEXTS;
import static eu.ideya.lingua.bg.audit.CollectionFixture.TSV;
import static eu.ideya.lingua.bg.audit.CollectionFixture.XML;
import static eu.ideya.lingua.bg.audit.CollectionFixture.json;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.audit.StressCoverage.Summary;
import eu.ideya.lingua.bg.interchange.ResourceProfile;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProjectionTest {
	@TempDir Path work;
	CollectionFixture fixture;

	@BeforeEach
	void setup() throws Exception {
		fixture = new CollectionFixture(work.resolve("tree"));
	}

	@Test
	void pins() throws Exception {
		fixture.projections();
		var collection = fixture.load();
		assertEquals(2, collection.inputs().size());
		for (var input : collection.inputs()) {
			var file = fixture.root.resolve(input.artifact());
			assertEquals(input.source().artifactSha256(), Fingerprint.read(file).sha256());
			var profile = fixture.root.resolve(input.profile().path());
			assertEquals(input.profile().sha256(), Fingerprint.read(profile).sha256());
			try (var stream = Files.newInputStream(profile)) {
				ResourceProfile.load(stream);
			}
		}
	}

	private Summary count() throws Exception {
		return StressCoverage.count(fixture.load(), fixture.root);
	}

	private void fails(String code) {
		var error = assertThrows(StressException.class, this::count);
		assertEquals(code, error.code());
		assertNull(error.getCause());
		assertEquals(0, error.getSuppressed().length);
	}

	@Test
	void inventoryIgnoresLexicalErrors() throws Exception {
		var entry = fixture.projection("xml", new byte[] {-1}, XML, TEXTS);
		ComparisonInputsTest.allow(fixture, entry);
		SourceVerification.verify(fixture.load(), fixture.root, work.resolve("run"));
		fails("RECORD_FAILED");
		Files.delete(fixture.root.resolve("xml.private"));
		entry.addProperty("language", "en");
		fails("BINDING_MISMATCH");
		entry.addProperty("language", "bg");
		var profile = fixture.metadata(entry, "profile");
		var field = profile.getAsJsonArray("fields").get(0).getAsJsonObject();
		field.add("path", field.get("texts"));
		fixture.pin(entry, "profile", profile);
		fails("BINDING_MISMATCH");
		field.remove("texts");
		fixture.pin(entry, "profile", profile);
		fails("BINDING_MISMATCH");
		for (var format : List.of("csv", "tsv")) {
			profile.add("input", json(TSV.replace("tsv", format)));
			var fields = profile.getAsJsonArray("fields");
			fields.set(0, json(COLUMN));
			if (format.equals("tsv")) {
				fields.add(json(COLUMN.replace("\"form\",", "\"lemma\",")));
				entry.getAsJsonArray("fields").add("lemma");
			}
			fixture.pin(entry, "profile", profile);
			fails("BINDING_MISMATCH");
		}
	}

	@Test
	void admissionBeforeAccess() throws Exception {
		fixture.projection("rows", new byte[0], TSV, COLUMN);
		var entry = fixture.projection("xml", new byte[0], XML, TEXTS);
		Files.delete(fixture.root.resolve("rows.private"));
		var review = fixture.metadata(entry, "manifest");
		review.getAsJsonObject("permissions").addProperty("transform", false);
		fixture.pin(entry, "manifest", review);
		fails("PERMISSION_DENIED");
	}

	@Test
	void mixed() throws Exception {
		fixture.projections();
		assertEquals(new Summary(2, 5, 3, 1, 0, 1, 0, 0, 0, 0, 0), count());
		try (var files = Files.walk(work)) {
			assertEquals(8, files.count());
		}
		Files.writeString(fixture.root.resolve("entries.private"), "changed");
		fails("DIGEST_MISMATCH");
	}

	@Test
	void exactChain() throws Exception {
		var bytes = new ByteArrayOutputStream();
		try (var gzip = new GZIPOutputStream(bytes)) {
			gzip.write(StressFixture.zip("rows", new byte[] {-1}));
		}
		fixture.projection("gzip", bytes.toByteArray(), TSV, COLUMN);
		fails("SELECTION_FAILED");
	}

	@Test
	void payloadLimit() throws Exception {
		var data = "form\nград".getBytes(UTF_8);
		var entry = fixture.projection("rows", data, TSV, COLUMN);
		var profile = fixture.metadata(entry, "profile");
		profile.add("container", json("{\"maxBytes\":6}"));
		fixture.pin(entry, "profile", profile);
		fails("SELECTION_FAILED");
	}

	@Test
	void skippedCorruption() throws Exception {
		var bytes = StressFixture.zip("rows", "form\nдом".getBytes(UTF_8));
		bytes[bytes.length - 22 - 46 - 4 + 16] ^= 1;
		var entry = fixture.projection("zip", bytes, TSV, COLUMN);
		var profile = fixture.metadata(entry, "profile");
		profile.add("container", json("{\"members\":[\"rows\"]}"));
		fixture.pin(entry, "profile", profile);
		fails("SELECTION_FAILED");
	}

	@Test
	void independentHeaders() throws Exception {
		var bytes = StressInputTest.nested(
			"form\tpos\nкни́га\tN".getBytes(UTF_8), "pos\tform\nV\tкни́га".getBytes(UTF_8)
		);
		var entry = fixture.projection("zip", bytes, TSV, COLUMN);
		var profile = fixture.metadata(entry, "profile");
		profile.add("container", json("{\"members\":[\"data.tar\",\"bg.dic\"]}"));
		fixture.pin(entry, "profile", profile);
		assertEquals(new Summary(2, 4, 2, 0, 0, 2, 0, 0, 0, 0, 0), count());
	}

	@Test
	void headerAndIndex() throws Exception {
		fixture.projection("header", "form".getBytes(UTF_8), TSV, COLUMN);
		assertEquals(new Summary(1, 1, 0, 0, 0, 1, 0, 0, 0, 0, 0), count());
		fixture.projection("index", "N\tград".getBytes(UTF_8), "{\"format\":\"tsv\"}",
			"{\"target\":\"form\",\"index\":2}");
		assertEquals(new Summary(2, 2, 0, 1, 0, 1, 0, 0, 0, 0, 0), count());
	}

	@Test
	void xml() throws Exception {
		fixture.projection("none", "<words/>".getBytes(UTF_8), XML, TEXTS);
		assertEquals(new Summary(1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0), count());
		var exclusions = "<entry/><entry><form/><form>бял дом</form><form>ѝ</form></entry>";
		var words = "<words>" + exclusions + "</words>";
		fixture.projection("excluded", words.getBytes(UTF_8), XML, TEXTS);
		assertEquals(new Summary(2, 3, 0, 0, 0, 0, 1, 1, 1, 0, 0), count());
		var root = "<r xmlns='urn:x'><f>к<b>ни</b>га</f><f/><f>книга</f></r>";
		fixture.projection("root", root.getBytes(UTF_8), "{\"format\":\"xml\"}",
			TEXTS.replace("[\"form\"]", "[\"{urn:x}f\"]"));
		assertEquals(new Summary(3, 6, 0, 2, 0, 0, 2, 1, 1, 0, 0), count());
	}

	@Test
	void badRows() throws Exception {
		for (var rows : List.of("", "x", "form\tform", "x\tform\nN\tград\nN")) {
			fixture = new CollectionFixture(Files.createTempDirectory(work, "tsv").resolve("r"));
			fixture.projection("rows", rows.getBytes(UTF_8), TSV, COLUMN);
			fails("RECORD_FAILED");
		}
	}

	@Test
	void lateXmlError() throws Exception {
		var bad = "<words><entry><form>град</form></entry><bad></words>";
		fixture.projection("bad", bad.getBytes(UTF_8), XML, TEXTS);
		fails("RECORD_FAILED");
	}
}
