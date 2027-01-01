package eu.ideya.lingua.bg.core;

import static eu.ideya.lingua.bg.core.BulgarianStress.analyze;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.core.BulgarianStress.MalformedMark;
import eu.ideya.lingua.bg.core.BulgarianStress.Reason;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

class BulgarianStressTest {
	@Test
	void acceptsAnyNonNullSpelling() {
		assertThrows(NullPointerException.class, () -> analyze(null));
		check("", "", false);
		check(" град ", " град ", false);
		check(" а́ а̀ ", " а а ", false, 1, 2);
	}

	@Test
	void independentImmutableResults() {
		var first = analyze("кни́га");
		var second = CompletableFuture.supplyAsync(() -> analyze("град"));
		var third = CompletableFuture.supplyAsync(() -> analyze("вода́"));
		assertEquals(List.of(), second.join().positions());
		assertEquals(List.of(2), third.join().positions());
		assertEquals(List.of(1), first.positions());
		for (var result : List.of(first, second.join(), third.join())) {
			assertThrows(UnsupportedOperationException.class, () -> result.positions().add(1));
			assertThrows(
				UnsupportedOperationException.class, () -> result.malformedMarks().clear()
			);
		}
	}

	private static void check(
		String input, String key, boolean standalone, Integer... positions
	) {
		var result = analyze(input);
		assertEquals(input, result.original());
		assertEquals(key, result.comparisonSpelling());
		assertEquals(standalone, result.isStandaloneGraveI());
		assertEquals(List.of(positions), result.positions());
		assertEquals(List.of(), result.malformedMarks());
	}

	@Test
	void numbersOnlyBulgarianVowels() {
		check("АЕИОУЪЙЬЮЯ\u0301", "АЕИОУЪЙЬЮЯ", false, 8);
		for (String vowels : List.of("аеиоуъюя", "АЕИОУЪЮЯ")) {
			String marked = vowels.replaceAll("(.)", "$1\u0301");
			check(marked, vowels, false, 1, 2, 3, 4, 5, 6, 7, 8);
		}
		check("майка́", "майка", false, 2);
		check("маи\u0306ка\u0301", "майка", false, 2);
	}

	@Test
	void keepsCaseAndAllPositions() {
		check("въ́лна", "вълна", false, 1);
		check("вълна́", "вълна", false, 2);
		check("вълна", "вълна", false);
		check("вода\u0301", "вода", false, 2);
		check("вода\u0300", "вода", false, 2);
		check("ВОДА\u0301", "ВОДА", false, 2);
		check("пла́нина̀", "планина", false, 1, 3);
	}

	@Test
	void standaloneGraveIRequiresTheWholeSpelling() {
		check("и", "и", false);
		check("ѝ", "ѝ", true);
		check("и\u0300", "ѝ", true);
		check("Ѝ", "Ѝ", true);
		check("И\u0300", "Ѝ", true);
		check("мѝр", "мир", false, 1);
		check("ми\u0300р", "мир", false, 1);
		check(" ѝ ", " и ", false, 1);
	}

	@Test
	void retainsMisplacedMarksAlongsideValidStress() {
		var result = analyze("\u0301к\u0300а\u0301");
		assertEquals("\u0301к\u0300а", result.comparisonSpelling());
		assertEquals(List.of(1), result.positions());
		var marks = result.malformedMarks();
		assertEquals(2, marks.size());
		checkMark(marks.get(0), 0x301, 0, Reason.MISPLACED);
		checkMark(marks.get(1), 0x300, 2, Reason.MISPLACED);
		assertThrows(UnsupportedOperationException.class, () -> marks.remove(0));
	}

	@Test
	void retainsEveryExtraAccent() {
		var result = analyze("а\u0301\u0301\u0300");
		assertEquals("а\u0301\u0300", result.comparisonSpelling());
		assertEquals(List.of(1), result.positions());
		var marks = result.malformedMarks();
		assertEquals(2, marks.size());
		checkMark(marks.get(0), 0x301, 2, Reason.REPEATED);
		checkMark(marks.get(1), 0x300, 3, Reason.REPEATED);
	}

	@Test
	void diagnosticsUseDecomposedCodePoints() {
		var result = analyze("😀й\u0301");
		assertEquals("😀й\u0301", result.comparisonSpelling());
		assertEquals(List.of(), result.positions());
		var marks = result.malformedMarks();
		assertEquals(1, marks.size());
		checkMark(marks.get(0), 0x301, 3, Reason.MISPLACED);
		var equivalent = analyze("😀и\u0306\u0301");
		assertEquals(marks, equivalent.malformedMarks());
		assertEquals(marks.hashCode(), equivalent.malformedMarks().hashCode());
	}

	@Test
	void spacingAndEnclosingMarksStayWithTheirBase() {
		var result = analyze("а\u0903\u0300\u20dd\u0301ь\u0300");
		assertEquals("а\u0903\u20dd\u0301ь\u0300", result.comparisonSpelling());
		assertEquals(List.of(1), result.positions());
		var marks = result.malformedMarks();
		assertEquals(2, marks.size());
		checkMark(marks.get(0), 0x301, 4, Reason.REPEATED);
		checkMark(marks.get(1), 0x300, 6, Reason.MISPLACED);
	}

	private static void checkMark(MalformedMark mark, int point, int index, Reason reason) {
		assertEquals(point, mark.codePoint());
		assertEquals(index, mark.nfdCodePointIndex());
		assertEquals(reason, mark.reason());
	}
}
