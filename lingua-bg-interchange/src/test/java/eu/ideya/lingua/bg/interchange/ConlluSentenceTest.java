package eu.ideya.lingua.bg.interchange;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ConlluSentenceTest {
	static ConlluRow row(String id) {
		String deps = id.contains(".") ? "1:dep" : "_";
		return new ConlluRow(id, "_", "_", "_", "_", "_", "_", "_", deps, "_");
	}

	@Test
	void literalColumnsAndImmutableLists() {
		var comments = new ArrayList<>(List.of("#\tѝ", "#\tѝ"));
		var word = new ConlluRow("1", "ѝ", "ѝ", "X", "bg", "B=x|A=y", "0", "root", "0:b", "_");
		var rows = new ArrayList<>(List.of(word, row("1.1"), row("1.10")));
		var sentence = new ConlluSentence(comments, rows);
		comments.clear();
		rows.clear();
		assertEquals(List.of("#\tѝ", "#\tѝ"), sentence.comments());
		assertEquals("1.1", sentence.rows().get(1).id());
		assertEquals("1.10", sentence.rows().getLast().id());
		assertEquals(
			List.of("1", "ѝ", "ѝ", "X", "bg", "B=x|A=y", "0", "root", "0:b", "_"),
			sentence.rows().getFirst().fields()
		);
		assertEquals(ConlluRow.Kind.WORD, word.kind());
		assertEquals(ConlluRow.Kind.EMPTY_NODE, row("0.1").kind());
		assertEquals(ConlluRow.Kind.MULTIWORD_TOKEN, row("1-2").kind());
		assertThrows(UnsupportedOperationException.class, sentence.rows()::clear);
		rows.add(null);
		assertThrows(NullPointerException.class, () -> new ConlluSentence(comments, rows));
		assertThrows(NullPointerException.class, () -> row(null));
	}

	private boolean valid(List<ConlluRow> rows) {
		return ConlluStructure.valid(new ConlluSentence(List.of(), rows));
	}

	@Test
	void rangesAndForwardReferences() {
		var span = ConlluStructure.parse("1-2\tab\t_\t_\t_\tTypo=Yes\t_\t_\t_\t_");
		var word = ConlluStructure.parse("1\ta b\ta b\t_\tbg\t_\t3\t_\t_\tx y");
		var rows = new ArrayList<>(List.of(row("0.1"), span, word));
		for(int i = 1; i <= 10; i++) rows.add(row("1." + i));
		rows.add(row("2"));
		assertFalse(valid(rows));
		rows.add(row("3"));
		assertTrue(valid(rows));
		var plus = new ConlluSentence(List.of("#\tglobal.columns ="), rows);
		assertFalse(ConlluStructure.valid(plus));
	}

	@Test
	void invalidStructure() {
		var idsToReject = List.of(
			"0", "01", "1.0", "1.01", "0-1", "١", "2147483648", "1-9999999999"
		);
		for(String id : idsToReject) {
			assertThrows(IllegalArgumentException.class, () -> row(id));
		}
		for(String ids : List.of(
			"0.1", "1 1", "2", "1 3", "1 1.2", "1 0.1", "1-2 1", "1 2-1 2", "1-1 1",
			"1-2 0.1 1 2", "1-2 1 2-3 2 3", "2-3 1 2 3"
		)) {
			assertFalse(valid(List.of(ids.split(" ")).stream()
				.map(ConlluSentenceTest::row).toList()), ids);
		}
		for(String bad : List.of("1\t_".repeat(8), "1\t_".repeat(10))) {
			assertThrows(IllegalArgumentException.class, () -> ConlluStructure.parse(bad));
		}
		for(String head : List.of("1.1", "00", "2", "2147483648")) {
			var word = new ConlluRow("1", "_", "_", "_", "_", "_", head, "_", "_", "_");
			assertFalse(valid(List.of(word)));
		}
		for(int i = 2; i < 9; i++) {
			var fields = new ArrayList<>(row("1-2").fields());
			fields.set(i, "x");
			var span = ConlluStructure.parse(String.join("\t", fields));
			assertFalse(valid(List.of(span, row("1"), row("2"))));
		}
		for(int i = 6; i <= 8; i++) {
			var fields = new ArrayList<>(row("0.1").fields());
			fields.set(i, i == 8 ? "_" : "x");
			assertFalse(valid(List.of(ConlluStructure.parse(String.join("\t", fields)), row("1"))));
		}
	}
}
