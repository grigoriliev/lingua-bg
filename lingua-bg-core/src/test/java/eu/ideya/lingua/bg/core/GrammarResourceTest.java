package eu.ideya.lingua.bg.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class GrammarResourceTest {
	private static final String PRONOUN = "90\nаз\tPpe-os1\nмене\tPpelas1";
	private final BgDictionary dict = new BgDictionary();

	private void load(String resource) {
		var stream = new TrackedInput(resource);
		BTBUtils.loadGrammarTypeResource(stream, dict);
		assertTrue(stream.closed);
	}

	@Test
	void pronounHeaderReplacesSyntheticType() {
		load(PRONOUN);
		var lemma = dict.getLemmas("аз")[0];
		assertEquals(754975376, lemma.grammLabelUid);
		assertEquals(754992272, dict.getLexemes("аз")[0].forms[0].grammLabelUid);
		assertArrayEquals(new WordEntry[]{lemma}, dict.findLemmas("мене"));
	}

	@Test
	void verbHeadersCarryForwardUntilReplaced() {
		load("142\nсъм\tVxitf-r1s\nси\tVxitf-r2s\nе\tVxitf-r3s\n\n"
			+ "бивам\tVxitf-r1s\nбиваш\tVxitf-r2s\n\n"
			+ "143\nбъда\tVyptf-r1s\nбъдеш\tVyptf-r2s");
		assertEquals(7, dict.getTokenCount());
		checkVerb("съм", 1191445648, "си", "е");
		checkVerb("бивам", 1191445648, "биваш");
		checkVerb("бъда", 1199836304, "бъдеш");
	}

	private void checkVerb(String word, int uid, String... words) {
		var lemma = dict.getLemmas(word)[0];
		assertEquals(uid, lemma.grammLabelUid);
		var forms = dict.getLexemes(word)[0].forms;
		assertEquals(words.length, forms.length);
		for (int i = 0; i < words.length; i++) {
			assertEquals(words[i], forms[i].word);
			assertEquals(lemma.id, forms[i].lemmaId);
			// Only the person field (bits 7 and 8) changes in this fixture.
			assertEquals(uid + (i + 1) * 128, forms[i].grammLabelUid);
		}
	}

	@ParameterizedTest
	@ResourceLock(Resources.SYSTEM_ERR)
	@ValueSource(strings = {"съм\tVxitf-r1s", "съм"})
	void malformedGroupLeavesCompletedLexeme(String row) {
		// The loader reports malformed rows via printStackTrace and returns.
		var errors = new ByteArrayOutputStream();
		var previous = System.err;
		try (var capture = new PrintStream(errors)) {
			System.setErr(capture);
			assertDoesNotThrow(() -> load(PRONOUN + "\n\n" + row));
		} finally {
			System.setErr(previous);
		}
		assertTrue(errors.toString().contains("IllegalArgumentException"));
		assertEquals(2, dict.getTokenCount());
		assertEquals("аз", dict.findLemmas("мене")[0].word);
		assertEquals(0, dict.findLemmas("съм").length);
	}
}
