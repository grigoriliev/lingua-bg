package eu.ideya.lingua.bg.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Tag("known-defect")
class KnownDefectTest {
	@Test
	void lateFormResolvesByLinkButTraversesUnderNextLemma() throws Exception {
		var dict = new BgDictionary();
		var book = dict.addWord("книга", 335544338, -1);
		dict.addWord("гора", 335544338, -1);
		var late = dict.addWord("книги", 335544354, book.id);
		assertArrayEquals(new WordEntry[]{book}, dict.findLemmas("книги"));
		assertEquals(0, dict.getLexemes("книга")[0].forms.length);
		assertArrayEquals(new WordEntry[]{late}, dict.getLexemes("гора")[0].forms);
	}

	@ParameterizedTest
	@CsvSource({"190,I", "191,T", "192,R"})
	void renderedClassIsMissingFromTypedParser(String type, String tag) {
		int uid = BgGrammarType.getTypeId(type);
		assertEquals(tag, BTBUtils.getTag(uid));
		assertEquals(-1, BTBUtils.getGrammLabelUid(tag, uid));
	}
}
