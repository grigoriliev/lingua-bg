package eu.ideya.lingua.bg.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ideya.lingua.bg.audit.StressCoverage.Summary;
import org.junit.jupiter.api.Test;

class StressCountsTest {
	private Summary count(String... lines) {
		var counts = new StressCounts();
		counts.payload();
		for (var line : lines) counts.accept(line);
		return counts.summary();
	}

	@Test
	void exclusionsBeforeShapeAndPositions() {
		var s = count("а\u0301\u0300", "ќа́", "́дом", "пла́нина̀");
		assertEquals(new Summary(1, 4, 1, 0, 1, 0, 0, 0, 0, 3, 0), s);
		assertEquals("1/1", s.coverage().orElseThrow().toString());
		s = count("ѝ", "и\u0300", "Ѝ", "И\u0300", "и", "мѝр");
		assertEquals(new Summary(1, 6, 1, 1, 0, 0, 0, 0, 4, 0, 0), s);
		assertEquals(2, s.eligible());
	}

	@Test
	void boundariesAndDuplicates() {
		var s = count("  град  ", "по-добъ́р", "маи\u0306ка́", "бял\u00a0дом", "\t", "");
		assertEquals(new Summary(1, 6, 2, 1, 0, 0, 2, 1, 0, 0, 0), s);
		s = count("Б\u0323", "\u0085дом\u00a0", "ма́ма", "ма́ма", "ќ а");
		assertEquals(new Summary(1, 5, 2, 2, 0, 0, 0, 1, 0, 0, 0), s);
		assertEquals("2/4", s.coverage().orElseThrow().toString());
	}

	@Test
	void rejectedTokens() {
		var s = count(
			"123", "книгa", "град!", "-дом", "дом-", "а--б", "#знак", "\u0323а", "а-\u0323а", "ы"
		);
		assertEquals(10, s.other());
		assertTrue(s.coverage().isEmpty());
	}
}
