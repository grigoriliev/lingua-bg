package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.CollectionFixture.COLUMN;
import static eu.ideya.lingua.bg.audit.CollectionFixture.TEXTS;
import static eu.ideya.lingua.bg.audit.CollectionFixture.TSV;
import static eu.ideya.lingua.bg.audit.CollectionFixture.XML;
import static eu.ideya.lingua.bg.audit.CollectionFixture.json;
import static eu.ideya.lingua.bg.audit.ComparisonInputsTest.allow;
import static eu.ideya.lingua.bg.audit.ComparisonInputsTest.side;
import static eu.ideya.lingua.bg.audit.StressComparison.Direction.A;
import static eu.ideya.lingua.bg.audit.StressComparison.Direction.B;
import static eu.ideya.lingua.bg.audit.StressComparison.Format.JSONL;
import static eu.ideya.lingua.bg.audit.StressComparison.compare;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import eu.ideya.lingua.bg.audit.StressComparison.Decision;
import eu.ideya.lingua.bg.audit.StressComparison.Direction;
import eu.ideya.lingua.bg.audit.StressComparison.Findings;
import eu.ideya.lingua.bg.audit.StressComparison.Format;
import eu.ideya.lingua.bg.audit.StressComparison.Limits;
import eu.ideya.lingua.bg.audit.StressComparison.Mapping;
import eu.ideya.lingua.bg.audit.StressComparison.Request;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProjectionComparisonTest {
	@TempDir Path work;
	CollectionFixture a;
	CollectionFixture b;
	JsonObject xml;
	Mapping mapping;
	Limits limits = Limits.DEFAULT;

	@BeforeEach
	void setup() throws Exception {
		a = new CollectionFixture(work.resolve("a"));
		b = new CollectionFixture(work.resolve("b"));
	}

	void pair() throws Exception {
		var rows = "form\tpos\nкни́га\tN\nкни́га\tV";
		allow(a, a.projection("rows", rows.getBytes(UTF_8), TSV, COLUMN));
		var words = "<words><entry><form>книга</form><form>вода́</form></entry></words>";
		xml = b.projection("xml", words.getBytes(UTF_8), XML, TEXTS);
		allow(b, xml);
	}

	Request request(Direction from, Format format) throws Exception {
		var out = format == null ? null : new Findings(format, work.resolve(from.name() + format));
		return new Request(side(a), side(b), mapping, from, limits, out);
	}

	void fails(String code) throws Exception {
		var r = request(A, JSONL);
		var error = assertThrows(ComparisonException.class, () -> compare(r));
		assertEquals(code, error.code());
		assertNull(error.getCause());
		assertEquals(0, error.getSuppressed().length);
		assertFalse(Files.exists(r.findings().runDirectory()));
	}

	@Test
	void directions() throws Exception {
		pair();
		for (var from : Direction.values()) {
			var expected = compare(request(from, null));
			assertEquals(1, expected.a().keys());
			assertEquals(2, expected.a().occurrences().marked());
			assertEquals(1, expected.a().occurrences().headers());
			assertEquals(2, expected.b().keys());
			assertEquals(1, expected.b().occurrences().marked());
			var decision = from == A ? Decision.UNMARKED_ONLY : Decision.ABSENT;
			assertEquals(1L, expected.decisions().get(decision));
			for (var format : Format.values()) {
				var r = request(from, format);
				assertEquals(expected, compare(r));
				var dir = r.findings().runDirectory();
				StressComparison.recheck(dir);
				if (format == Format.TSV) {
					var text = Files.readString(dir.resolve("findings.tsv"));
					assertEquals(from == A ? "" : "вода́\n", text);
				} else {
					var row = json(Files.readString(dir.resolve("findings.jsonl")));
					var pattern = row.getAsJsonArray("b").get(0).getAsJsonObject();
					var link = pattern.getAsJsonArray("links").get(0).getAsJsonObject();
					assertEquals(1, link.get("record").getAsInt());
					assertEquals(from == A ? 1 : 2, link.get("subrecord").getAsInt());
					if (from == A) {
						var left = row.getAsJsonArray("a").get(0).getAsJsonObject();
						assertEquals("[1]", left.get("positions").toString());
						assertEquals(2, left.get("count").getAsInt());
					}
				}
			}
		}
	}

	@Test
	void rolesAndRestrictedEvidence() throws Exception {
		pair();
		allow(a, a.form("lines", StressFixture.A, false));
		var profile = b.metadata(xml, "profile");
		profile.getAsJsonArray("fields").get(0).getAsJsonObject().addProperty("target", "lemma");
		xml.getAsJsonArray("fields").set(0, new JsonPrimitive("lemma"));
		b.pin(xml, "profile", profile);
		var file = a.root.resolve("lines.private");
		Files.delete(file);
		fails("INCOMPATIBLE_ROLE");
		mapping = new Mapping("form", "lemma");
		var review = b.metadata(xml, "manifest");
		review.getAsJsonObject("scope").addProperty("retainSourcePositions", false);
		b.pin(xml, "manifest", review);
		fails("EVIDENCE_FORBIDDEN");
		Files.write(file, StressFixture.A);
		var summary = compare(request(A, null));
		assertEquals(7, summary.a().occurrences().marked());
		assertEquals(summary, compare(request(A, Format.TSV)));
	}

	@Test
	void archiveLinksAndLimits() throws Exception {
		var rows = "form\nкни́га".getBytes(UTF_8);
		var gzip = new ByteArrayOutputStream();
		try (var stream = new GZIPOutputStream(gzip)) {
			stream.write(rows);
		}
		var bytes = StressInputTest.nested(rows, gzip.toByteArray());
		var entry = a.projection("zip", bytes, TSV, COLUMN);
		allow(a, entry);
		var profile = a.metadata(entry, "profile");
		profile.add("container", json("{\"members\":[\"data.tar\",\"bg.dic\"]}"));
		a.pin(entry, "profile", profile);
		allow(b, b.form("empty", new byte[0], false));
		limits = new Limits(10, 10, 10, 1000, 100, 1, 2000);
		fails("LIMIT");
		limits = new Limits(10, 10, 10, 1000, 100, 10, 100);
		fails("LIMIT");
		limits = Limits.DEFAULT;
		compare(request(A, JSONL));
		var row = json(Files.readString(work.resolve("AJSONL/findings.jsonl")));
		var links = row.getAsJsonArray("a").get(0).getAsJsonObject().getAsJsonArray("links");
		assertEquals(2, links.size());
		for (int i = 0; i < 2; i++) {
			var link = links.get(i).getAsJsonObject();
			assertEquals(2, link.get("record").getAsInt());
			assertTrue(link.get("subrecord").isJsonNull());
			var layer = link.getAsJsonArray("layers").get(1).getAsJsonObject();
			assertEquals("TAR", layer.get("kind").getAsString());
			if (i == 1) {
				var compressor = link.getAsJsonArray("layers").get(2).getAsJsonObject();
				assertEquals("GZIP", compressor.get("kind").getAsString());
				assertEquals(0, compressor.get("position").getAsInt());
			}
			assertEquals(1 + i * 2, layer.get("position").getAsInt());
		}
	}

	@Test
	void gapsAndReview() throws Exception {
		var words = """
			<words><entry/><entry><form>кни́га</form><form/><form>кни́га</form>
			<form>а́̀</form></entry></words>
			""";
		allow(a, a.projection("xml", words.getBytes(UTF_8), XML, TEXTS));
		allow(b, b.form("empty", new byte[0], false));
		limits = new Limits(10, 10, 10, 1000, 100, 2, 2000);
		fails("LIMIT");
		limits = Limits.DEFAULT;
		compare(request(A, JSONL));
		var lines = Files.readAllLines(work.resolve("AJSONL/findings.jsonl"));
		var pattern = json(lines.getFirst()).getAsJsonArray("a").get(0).getAsJsonObject();
		var links = pattern.getAsJsonArray("links");
		links.add(json(lines.getLast()).getAsJsonArray("links").get(0));
		assertEquals(List.of(1, 3, 4), links.asList().stream()
			.map(link -> link.getAsJsonObject().get("subrecord").getAsInt()).toList());
		links.forEach(link -> assertEquals(2, link.getAsJsonObject().get("record").getAsInt()));
	}

	@Test
	void lateFailure() throws Exception {
		pair();
		var bad = "<words><entry><form>град</form></entry><bad></words>";
		allow(b, b.projection("bad", bad.getBytes(UTF_8), XML, TEXTS));
		fails("RECORD_FAILED");
	}

	JsonObject report(String name) throws Exception {
		var dir = work.resolve(name);
		compare(new Request(side(a), side(b), null, A, limits, new Findings(JSONL, dir)));
		StressComparison.recheck(dir);
		var text = Files.readString(dir.resolve("report.json"));
		for (var secret : List.of("recordPath", "texts", "column", "runId", ".private", "книга")) {
			assertFalse(text.contains(secret));
		}
		return json(text);
	}

	String hash(JsonObject report, String side, int index) {
		var input = report.getAsJsonArray(side).get(index).getAsJsonObject();
		return input.get("configurationSha256").getAsString();
	}

	@Test
	void vectors() throws Exception {
		pair();
		allow(a, a.form("text", StressFixture.A, false));
		var zip = StressFixture.zip("bg.dic", StressFixture.B);
		allow(b, b.form("dic", zip, true));
		var first = report("first");
		assertEquals(first, report("again"));
		// Independently serialized compact policy, reader, projection and limits.
		assertEquals("28291184eabde60a96e1ba50af68808058945abe85d3cb9fdd70cf5406a6e273",
			hash(first, "a", 0));
		assertEquals("ea34db778cc927192a05acb1898f3291195e0786c9948116a9e60f38e2be8be6",
			hash(first, "b", 0));
		assertEquals("2e85f5f20e14cefac2d8d74f8c119be96a30fadbecc19436eb240ddacf0d9c59",
			hash(first, "a", 1));
		assertEquals("d1595b9c79e3de895bfcc49e881d8333b55686f11d5e8d79197ae604560a1c4c",
			hash(first, "b", 1));
		var profile = b.metadata(xml, "profile");
		var field = profile.getAsJsonArray("fields").get(0).getAsJsonObject();
		field.getAsJsonArray("texts").set(0, new JsonPrimitive("other"));
		b.pin(xml, "profile", profile);
		var changed = report("changed");
		assertNotEquals(hash(first, "b", 0), hash(changed, "b", 0));
		var before = first.getAsJsonArray("b").get(0).getAsJsonObject();
		var after = changed.getAsJsonArray("b").get(0).getAsJsonObject();
		assertEquals(before.get("sha256"), after.get("sha256"));
		assertNotEquals(before.get("profileSha256"), after.get("profileSha256"));
	}
}
