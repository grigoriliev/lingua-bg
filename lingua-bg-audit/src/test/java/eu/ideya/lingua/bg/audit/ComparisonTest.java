package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.StressComparison.Direction.A;
import static eu.ideya.lingua.bg.audit.StressComparison.Direction.B;
import static eu.ideya.lingua.bg.audit.StressComparison.Format.JSONL;
import static eu.ideya.lingua.bg.audit.StressComparison.Format.TSV;
import static eu.ideya.lingua.bg.audit.StressCoverage.Format.HUNSPELL_DIC;
import static eu.ideya.lingua.bg.audit.StressCoverage.Format.TEXT;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ideya.lingua.bg.audit.StressComparison.Decision;
import eu.ideya.lingua.bg.audit.StressComparison.Direct;
import eu.ideya.lingua.bg.audit.StressComparison.Direction;
import eu.ideya.lingua.bg.audit.StressComparison.Findings;
import eu.ideya.lingua.bg.audit.StressComparison.Format;
import eu.ideya.lingua.bg.audit.StressComparison.Limits;
import eu.ideya.lingua.bg.audit.StressComparison.Request;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ComparisonTest {
	@TempDir Path work;

	static Request roadmap(Path work, Direction from, Findings out) {
		var a = new Direct(work.resolve("A.zip"), TEXT, List.of("words.txt"), "bg", "form");
		var b = new Direct(work.resolve("B.zip"), HUNSPELL_DIC, List.of("bg.dic"), "bg", "form");
		return new Request(a, b, null, from, Limits.DEFAULT, out);
	}

	static Direct text(Path path) {
		return new Direct(path, TEXT, List.of(), "bg", "form");
	}

	Request plain(String a, String b, Format format, Limits limits) throws Exception {
		var left = text(Files.writeString(work.resolve("left"), a));
		var right = text(Files.writeString(work.resolve("right"), b));
		var out = format == null ? null : new Findings(format, work.resolve("run"));
		return new Request(left, right, null, A, limits, out);
	}

	void check(Request request, Long... expected) throws Exception {
		var c = new Comparison(request);
		var values = Arrays.stream(Decision.values()).map(c.summary.decisions()::get).toList();
		assertEquals(List.of(expected), values);
		assertEquals(
			c.origin.totals().markedKeys(), values.stream().mapToLong(Long::longValue).sum()
		);
	}

	@Test
	void directions() throws Exception {
		StressFixture.write(work);
		var a = roadmap(work, A, null);
		var b = roadmap(work, B, null);
		check(a, 1L, 1L, 1L, 0L, 1L);
		check(b, 1L, 0L, 1L, 0L, 1L);
		var more = Files.readString(work.resolve("bg.dic")) + "въ́лна\n";
		Files.write(work.resolve("B.zip"), StressFixture.zip("bg.dic", more.getBytes(UTF_8)));
		check(a, 1L, 1L, 0L, 0L, 2L);
		check(b, 1L, 0L, 0L, 1L, 1L);
	}

	@Test
	void patterns() throws Exception {
		var r = plain("вода́\nвода̀\nвода\nВода́\nѝ", "вода\nвода̀", null, Limits.DEFAULT);
		check(r, 1L, 0L, 0L, 0L, 1L);
		var c = new Comparison(r);
		assertEquals(2, c.a.totals().keys());
		assertEquals(1, c.a.counts.summary().standaloneGraveI());
		var patterns = c.a.words.get("вода").variants;
		assertEquals(2, patterns.get(List.of(2)).count);
		assertEquals(1, patterns.get(List.of()).count);
		check(plain("пла́нина̀", "пла́нина\nпланина́\nпланина́̀", null, Limits.DEFAULT),
			0L, 0L, 1L, 0L, 0L);
		for (var s : List.of("", "град")) {
			check(plain(s, "", null, Limits.DEFAULT), 0L, 0L, 0L, 0L, 0L);
		}
	}

	void limit(Request r) {
		assertEquals("LIMIT", assertThrows(StressException.class, () -> new Comparison(r)).code());
	}

	@Test
	void budgets() throws Exception {
		var exact = new Limits(2, 2, 2, 10, 2, 2, 1000);
		new Comparison(plain("а́", "а́", null, exact));
		limit(plain("а́", "а́\nб", null, exact));
		limit(plain("а́\nа", "а́", null, exact));
		limit(plain("а́а́", "а́", null, exact));
		limit(plain("аааааа", "", null, exact));
		new Comparison(plain("а́\nа̀", "", TSV, exact));
		limit(plain("а́\nа̀", "", TSV, new Limits(2, 2, 1, 100, 2, 2, 1000)));
		limit(plain("а́\nа̀", "", TSV, new Limits(2, 2, 2, 9, 2, 2, 1000)));
		new Comparison(plain("а́\nа́", "", JSONL, exact));
		var trace = new Limits(2, 2, 2, 100, 10, 2, 1000);
		limit(plain("а́\nа́\nа́", "", JSONL, trace));
		assertThrows(
			ArithmeticException.class, () -> Comparison.charge(Long.MAX_VALUE, 1, Long.MAX_VALUE)
		);
	}

	@Test
	void isolated() throws Exception {
		var small = new Limits(1, 1, 1, 20, 1, 1, 1);
		var r = plain("а́\nа́\nа́", "", null, small);
		var t = new Request(r.a(), r.b(), null, A, small, new Findings(TSV, work));
		try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
			var future = pool.submit(() -> new Comparison(r));
			var other = new Comparison(t);
			for (var c : List.of(future.get(), other)) {
				var support = c.a.words.get("а").variants.firstEntry().getValue();
				assertEquals(3, support.count);
				assertTrue(support.links.isEmpty());
			}
		}
	}
}
