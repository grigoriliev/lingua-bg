package eu.ideya.lingua.bg.audit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Diagnostic;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Limits;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class InventoryKeysTest {
	@Test
	void population() {
		var keys = new InventoryBudget(Limits.DEFAULT).new Keys();
		var counts = new StressCounts((value, _, _, _) -> keys.accept(value), false);
		List.of(
			" град ", "град", "град", "гра́д", "гра̀д", "бял-дом",
			" ", "бял дом", "ѝ", "а́́", "книгa"
		).forEach(counts::accept);
		assertEquals(Set.of(" град ", "град", "гра́д", "гра̀д", "бял-дом"), keys.exact);
		assertEquals(Set.of("град", "бял-дом"), keys.core);
		var expected = new StressCoverage.Summary(0, 11, 2, 4, 0, 0, 1, 1, 1, 1, 1);
		assertEquals(expected, counts.summary());
	}

	@Test
	void limits() {
		var value = Candidate.classify("а");
		var keys = new InventoryBudget(new Limits(2, 4, 1, 1)).new Keys();
		keys.accept(value);
		keys.accept(value);
		for (var limits : List.of(new Limits(1, 4, 1, 1), new Limits(2, 3, 1, 1))) {
			var small = new InventoryBudget(limits).new Keys();
			assertThrows(ArithmeticException.class, () -> small.accept(value));
		}
	}

	private List<Diagnostic> groups(List<String> values, boolean examples) {
		var diagnostics = new InventoryDiagnostics(new InventoryBudget(Limits.DEFAULT), examples);
		for (var id : List.of("z", "a")) {
			for (var value : values) diagnostics.accept(id, Candidate.classify(value));
		}
		return diagnostics.results("form");
	}

	@Test
	void independentFoldsAndOrderedExamples() {
		var values = new ArrayList<>(List.of(
			"град ", " град ", "Град", "кни́га", "книга", "книга", "книгa",
			"бял\u00a0дом", "бял-дом", "бял-дoм", "град!", "x", "х"
		));
		var rows = groups(values, true);
		Collections.reverse(values);
		assertEquals(rows, groups(values, true));
		assertEquals(List.of(1L, 1L, 1L, 1L, 2L), rows.stream().map(Diagnostic::groups).toList());
		var pair = rows.get(1).examples().getFirst();
		assertEquals(" град ", pair.first().value());
		assertEquals("Град", pair.second().value());
		assertEquals(List.of("z", "a"), pair.first().inputs());
		assertEquals(pair.first().inputs(), pair.second().inputs());
		for (var row : groups(values, false)) assertNull(row.examples());
	}

	@Test
	void finiteMap() {
		var values = List.of("дaeopcxAEOPCX", "даеорсхАЕОРСХ", "дy", "ду", "a", "а");
		assertEquals(1, groups(values, false).getLast().groups());
	}
}
