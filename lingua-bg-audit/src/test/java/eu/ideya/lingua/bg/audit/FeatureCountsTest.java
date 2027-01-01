package eu.ideya.lingua.bg.audit;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.audit.LexicalFeatureCoverage.Feature;
import eu.ideya.lingua.bg.audit.LexicalFeatureCoverage.Input;
import eu.ideya.lingua.bg.audit.LexicalFeatureCoverage.Progress;
import eu.ideya.lingua.bg.interchange.JsonValue.StringValue;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class FeatureCountsTest {
	private Input count(boolean xml, String fields, String... rows) throws Exception {
		var counts = new FeatureCounts(xml, List.of(fields.split(" ")));
		try (var sink = new ProjectionSink(counts::accept)) {
			for (var row : rows) sink.write((row.strip() + "\n").getBytes(UTF_8));
		}
		int n = rows.length;
		var result = counts.result("id", new Progress(1, n, n, 0, n));
		result.features().forEach((name, f) -> {
			if (f == null) return;
			long total = f.unit().equals("form")
				? result.units().form() + result.blanks().form() : n;
			assertEquals(total, f.eligible() + f.excluded().values().stream()
				.mapToLong(Long::longValue).sum(), name);
		});
		return result;
	}

	@Test
	void occurrences() throws Exception {
		var rows = count(false, "lemma form pos tag syllabification", """
			{"lemma":"коса","form":"коса","pos":"N","tag":"N1","syllabification":""}
			""", """
			{"lemma":"кося","form":"коса","pos":"V","tag":"V1","syllabification":" "}
			""");
		assertEquals(2, rows.units().analysis());
		assertNull(rows.units().entry());
		assertEquals(2, rows.units().form());
		assertEquals(1, rows.units().spelling());
		assertEquals(2, rows.features().get("pos").observed());
		assertEquals(2, rows.features().get("tag").observed());
		assertEquals(2, rows.features().get("syllabification").missing());
		assertNull(rows.features().get("translation"));
		assertEquals(0, count(false, "form tag").features().get("tag").eligible());

		var entries = count(true, "lemma form sense", """
			{"lemma":["книга","\u00a0"],"form":["книга","книга",""],"sense":["a","b","c"]}
			""", """
			{"lemma":[],"form":[],"sense":[]}
			""");
		assertNull(entries.units().analysis());
		assertEquals(2, entries.units().entry());
		assertEquals(1, entries.units().lemma());
		assertEquals(1, entries.blanks().lemma());
		assertEquals(2, entries.units().form());
		assertEquals(1, entries.blanks().form());
		assertEquals(1, entries.units().spelling());
		assertEquals(new Feature("entry", 1, 1, 0, 0, Map.of()), entries.features().get("sense"));
	}

	@Test
	void exact() throws Exception {
		var entry = count(true, "form", """
			{"form":["град","Град","град ","гра́д"]}
			""");
		assertEquals(4, entry.units().spelling());
		assertEquals(1, count(false, "form", "{\"form\":\"град\"}").units().spelling());
	}

	@Test
	void limits() throws Exception {
		for (int limit : List.of(100000, 1024)) {
			var counts = new FeatureCounts(false, List.of("form"));
			for (int i = 0; i <= limit; i++) {
				var text = Integer.toString(i % limit);
				if (limit == 1024) text = " ".repeat(16384 - text.length()) + text;
				counts.accept(Map.of("form", new StringValue(text)));
			}
			long n = limit + 1;
			var units = counts.result("id", new Progress(1, n, n, 0, n)).units();
			assertEquals(n, units.form());
			assertEquals(limit, units.spelling());
			assertThrows(ArithmeticException.class, () ->
				counts.accept(Map.of("form", new StringValue("x")))
			);
		}
		var counts = new FeatureCounts(false, List.of("form"));
		var field = FeatureCounts.class.getDeclaredField("parents");
		field.setAccessible(true);
		field.setLong(counts, Long.MAX_VALUE);
		assertThrows(ArithmeticException.class, () ->
			counts.accept(Map.of("form", new StringValue("x")))
		);
	}

	@Test
	void qualified() throws Exception {
		var f = count(true, "form frequency scale", """
			{"form":[],"frequency":["0"],"scale":["count"]}
			""", """
			{"form":[],"frequency":["4"],"scale":[" "]}
			""", """
			{"form":[],"frequency":["2","3"],"scale":["count"]}
			""", """
			{"form":[],"frequency":[""],"scale":["count"]}
			""").features();
		assertEquals(new Feature("entry", 1, 1, 1, 1, Map.of()), f.get("frequency"));
		assertEquals(new Feature("entry", 1, 1, 0, 1, Map.of("inapplicable", 1L)), f.get("scale"));
		var names = "form pronunciation notation translation identifier syllabification";
		var supplied = count(true, names, """
			{"form":[],"pronunciation":["a","b"],"notation":["IPA","IPA"],"translation":["a","b"],
			"identifier":["1","2"],"syllabification":["a","b"]}
			""".replace("\n", "")).features();
		for (var name : names.substring(5).split(" ")) {
			assertEquals(1, supplied.get(name).observed());
		}
		var conflicts = count(true, "form pronunciation notation frequency scale", """
			{"form":[],"pronunciation":["a"],"notation":["A","a"],"frequency":["4"],"scale":["a","b"]}
			""").features();
		for (var name : List.of("pronunciation", "notation", "frequency", "scale")) {
			assertEquals(1, conflicts.get(name).conflicting());
		}
		var missing = count(false, "form pronunciation frequency", """
			{"form":"град","pronunciation":"a","frequency":"5"}
			""").features();
		assertNull(missing.get("notation"));
		assertNull(missing.get("scale"));
		assertEquals(1, missing.get("pronunciation").unverified());
		assertEquals(1, missing.get("frequency").unverified());
	}

	@Test
	void stress() throws Exception {
		var features = count(true, "form", """
			{"form":["кни́га","град","бял дом","ѝ","","а́́","123"]}
			""").features();
		var excluded = Map.of(
			"layout", 1L, "phrases", 1L, "standaloneGraveI", 1L, "malformed", 1L, "other", 1L
		);
		assertEquals(new Feature("form", 1, 1, 0, 0, excluded), features.get("stress"));
		assertNull(features.get("pronunciation"));
	}
}
