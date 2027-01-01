package eu.ideya.lingua.bg.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;

class DictionaryTest {
	private final BgDictionary dict = new BgDictionary();

	@Test
	void analysesShareSpellingAndResolveOnce() throws Exception {
		var lemma = dict.addWord("книга", 335544338, -1);
		var first = dict.addWord("книги", 335544354, lemma.id);
		var second = dict.addWord("книги", 335544358, lemma.id);
		assertEquals(2, dict.size());
		assertEquals(3, dict.getTokenCount());
		assertArrayEquals(new WordEntry[]{first, second}, dict.getLexemes("книга")[0].forms);
		assertArrayEquals(new WordEntry[]{lemma}, dict.findLemmas("книги"));
		assertEquals(0, dict.getLemmas("книги").length);
	}

	@Test
	void duplicatePolicy() throws Exception {
		var lemma = dict.addWord("книга", 335544338, -1);
		assertNull(dict.addWord("книга", 335544338, -1));
		assertEquals(1, dict.getTokenCount());
		assertEquals(1, dict.size());
		dict.addWord("книги", 335544354, lemma.id);
		var copy = new WordEntry("книги", lemma.id, 335544354);
		assertSame(copy, dict.addWord(copy, false));
		assertEquals(3, dict.getTokenCount());
		assertEquals(2, dict.size());
	}

	@Test
	void formIsAlsoAHeadword() throws Exception {
		var first = dict.addWord("книга", 335544338, -1);
		dict.addWord("книги", 335544354, first.id);
		var second = dict.addWord("книги", 335544354, -1);
		var result = dict.findLemmas("книги");
		assertEquals(2, result.length);
		assertEquals(Set.of(first, second), Set.of(result));
		assertArrayEquals(new WordEntry[]{second}, dict.getLemmas("книги"));
	}

	@Test
	void exactSpellingAndPartialTags() throws Exception {
		var lemma = dict.addWord("книга", 335544338, -1);
		dict.addWord("книги", 335544354, lemma.id);
		assertEquals(0, dict.getLemmas("КНИГИ").length);
		assertEquals(0, dict.findLemmas("КНИГИ").length);
		assertArrayEquals(new WordEntry[]{lemma}, dict.findLemmas("книги", "N-f"));
		assertEquals(0, dict.findLemmas("книги", "V").length);
	}

	@Test
	void generatedBatchStopsAtNextLemmaAndSkipsIdGaps() throws Exception {
		var lemma = dict.addWord("книга", 335544338, -1);
		var first = new WordEntry("книги", lemma.id, 335544354);
		new BgDictionary().addWord("друга", 335544338, -1);
		var second = new WordEntry(
			"книгата", lemma.id, BTBUtils.getGrammLabelUid("Ncfsd", 40 << 23)
		);
		var batch = new WordEntry[]{first, second};
		for (var form : batch) assertSame(form, dict.addWord(form));
		dict.addWord("вода", 335544338, -1);
		var last = dict.addWord("гора", 335544338, -1);
		var end = dict.addWord("гори", 335544354, last.id);

		assertTrue(second.id > first.id + 1);
		var forms = dict.getLexemes("книга")[0].forms;
		assertEquals(batch.length, forms.length);
		for (int i = 0; i < forms.length; i++) {
			assertSame(batch[i], forms[i]);
			assertEquals(lemma.id, forms[i].lemmaId);
		}
		assertEquals(0, dict.getLexemes("вода")[0].forms.length);
		assertArrayEquals(new WordEntry[]{end}, dict.getLexemes("гора")[0].forms);
	}

	@Test
	void stressComparisonIsOptInAndConsumesNoEntryIds() throws Exception {
		var lemma = dict.addWord("книга", 335544338, -1);
		var result = BulgarianStress.analyze("кни́га");
		var next = new WordEntry("книги", lemma.id, 335544354);
		assertEquals(lemma.id + 1, next.id);
		assertEquals(0, dict.getLemmas(result.original()).length);
		assertArrayEquals(new WordEntry[]{lemma}, dict.getLemmas(result.comparisonSpelling()));
	}
}
