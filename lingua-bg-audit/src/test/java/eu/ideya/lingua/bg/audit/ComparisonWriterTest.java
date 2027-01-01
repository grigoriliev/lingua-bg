package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.ComparisonTest.roadmap;
import static eu.ideya.lingua.bg.audit.ComparisonTest.text;
import static eu.ideya.lingua.bg.audit.StressComparison.Direction.A;
import static eu.ideya.lingua.bg.audit.StressComparison.Direction.B;
import static eu.ideya.lingua.bg.audit.StressComparison.Format.JSONL;
import static eu.ideya.lingua.bg.audit.StressComparison.Format.TSV;
import static eu.ideya.lingua.bg.audit.StressCoverage.Format.HUNSPELL_DIC;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ideya.lingua.bg.audit.StressComparison.Direct;
import eu.ideya.lingua.bg.audit.StressComparison.Findings;
import eu.ideya.lingua.bg.audit.StressComparison.Limits;
import eu.ideya.lingua.bg.audit.StressComparison.Request;
import eu.ideya.lingua.bg.interchange.RecordFormatException;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ComparisonWriterTest {
	@TempDir Path work;

	String write(Request request) throws Exception {
		var out = new ByteArrayOutputStream();
		var count = new ComparisonWriter(new Comparison(request)).write(out);
		var text = out.toString(UTF_8);
		assertEquals(count, text.lines().count());
		return text;
	}

	@Test
	void roadmapBytes() throws Exception {
		StressFixture.write(work);
		var r = roadmap(work, A, new Findings(JSONL, work));
		var lines = write(r);
		assertEquals(lines, write(r));
		var rows = lines.lines().map(CollectionFixture::json).toList();
		assertEquals(List.of("вода", "вълна", "книга", "планина"),
			rows.stream().map(row -> row.get("spelling").getAsString()).toList());
		assertTrue(rows.get(2).get("b").toString().contains("\"positions\":[]"));
		var last = rows.getLast();
		assertEquals("[]", last.get("b").toString());
		var pattern = last.getAsJsonArray("a").get(0).getAsJsonObject();
		assertEquals("[3]", pattern.get("positions").toString());
		assertEquals(2, pattern.get("count").getAsInt());
		for (int i = 0; i < 2; i++) {
			var link = pattern.getAsJsonArray("links").get(i).getAsJsonObject();
			assertEquals(5 + i, link.get("record").getAsInt());
			assertEquals("планина́", link.get("candidate").getAsString());
		}
		assertEquals("планина́\n", write(roadmap(work, A, new Findings(TSV, work))));
		assertEquals("река́\n", write(roadmap(work, B, new Findings(TSV, work))));
	}

	@Test
	void variants() throws Exception {
		var a = text(Files.writeString(work.resolve("a"), " въ́лна \nвълна́\nвъ́лна\nвълна"));
		var b = text(Files.createFile(work.resolve("b")));
		var r = new Request(a, b, null, A, Limits.DEFAULT, new Findings(TSV, work));
		assertEquals("въ́лна\nвълна́\n", write(r));
		Files.writeString(b.input(), "вълна");
		assertEquals("", write(r));
		var json = write(new Request(a, b, null, A, Limits.DEFAULT, new Findings(JSONL, work)));
		var patterns = CollectionFixture.json(json).getAsJsonArray("a");
		assertEquals(List.of("[]", "[1]", "[2]"), patterns.asList().stream()
			.map(p -> p.getAsJsonObject().get("positions").toString()).toList());
	}

	@Test
	void nested() throws Exception {
		var dic = "1\n\nпла́нина̀/A st:secret".getBytes(UTF_8);
		var file = Files.write(work.resolve("zip"), StressInputTest.nested(dic, dic));
		var a = new Direct(file, HUNSPELL_DIC, StressInputTest.CHAIN, "bg", "form");
		var b = text(Files.createFile(work.resolve("b")));
		var json = write(new Request(a, b, null, A, Limits.DEFAULT, new Findings(JSONL, work)));
		var pattern = CollectionFixture.json(json).getAsJsonArray("a").get(0).getAsJsonObject();
		assertTrue(pattern.get("multiple").getAsBoolean());
		for (int i = 0; i < 2; i++) {
			var link = pattern.getAsJsonArray("links").get(i).getAsJsonObject();
			assertEquals(3, link.get("record").getAsInt());
			assertTrue(link.get("subrecord").isJsonNull());
			assertEquals("пла́нина̀", link.get("candidate").getAsString());
			assertEquals(1 + i * 2,
				link.getAsJsonArray("layers").get(1).getAsJsonObject().get("position").getAsInt());
		}
	}

	@Test
	void reviewsAndBytes() throws Exception {
		var a = text(Files.writeString(work.resolve("a"), "а́"));
		var b = text(Files.writeString(work.resolve("b"), "а́̀"));
		var out = new Findings(JSONL, work);
		var lines = write(new Request(a, b, null, A, Limits.DEFAULT, out));
		var rows = lines.lines().map(CollectionFixture::json).toList();
		assertEquals("ABSENT", rows.getFirst().get("decision").getAsString());
		assertEquals("B", rows.getLast().get("side").getAsString());
		assertEquals("[{\"reason\":\"REPEATED\",\"nfdCodePointIndex\":2}]",
			rows.getLast().get("marks").toString());
		int n = lines.lines().mapToInt(line -> line.getBytes(UTF_8).length).max().orElseThrow();
		var exact = new Limits(2, 1, 1, 100, 2, 2, n);
		assertEquals(lines, write(new Request(a, b, null, A, exact, out)));
		var small = new Limits(2, 1, 1, 100, 2, 2, n - 1);
		var error = assertThrows(RecordFormatException.class, () ->
			write(new Request(a, b, null, A, small, out))
		);
		assertEquals(RecordFormatException.Reason.LIMIT, error.reason());
	}
}
