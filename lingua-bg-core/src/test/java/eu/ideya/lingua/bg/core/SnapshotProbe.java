package eu.ideya.lingua.bg.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Run in a fresh JVM to isolate the class-wide entry counter. */
public final class SnapshotProbe {
	public static void main(String[] args) throws Exception {
		var dict = new BgDictionary();
		switch (args[0]) {
			case "write", "writeSparse" -> {
				var lemma = dict.addWord("книга", 335544338, -1);
				boolean sparse = args[0].equals("writeSparse");
				if (sparse) allocate(5);
				var form = dict.addWord("книги", 335544354, lemma.id);
				assertEquals(1, lemma.id);
				assertEquals(sparse ? 7 : 2, form.id);
				dict.writeToFile(args[1]);
			}
			case "read" -> {
				dict.readFromFile(args[1]);
				var book = dict.getLemmas("книга")[0];
				var books = dict.getWords("книги")[0];
				var forest = dict.addWord("гора", 335544338, -1);
				assertEquals(3, forest.id);
				var forests = dict.addWord("гори", 335544354, forest.id);
				assertEquals(4, forests.id);
				assertEquals(4, dict.getTokenCount());
				checkLexeme(dict, book, books);
				checkLexeme(dict, forest, forests);
			}
			case "readSparse" -> {
				dict.readFromFile(args[1]);
				assertEquals(8, new WordEntry("гора", -1, 335544338).id);
			}
			case "readAfterTwelve" -> {
				allocate(12);
				dict.readFromFile(args[1]);
				assertEquals(13, new WordEntry("гора", -1, 335544338).id);
			}
			case "readEmpty" -> {
				dict.writeToFile(args[1]);
				allocate(5);
				dict.readFromFile(args[1]);
				assertEquals(6, new WordEntry("гора", -1, 335544338).id);
			}
			default -> throw new IllegalArgumentException(args[0]);
		}
	}

	private static void allocate(int count) {
		for (int i = 0; i < count; i++) new WordEntry("град", -1, 8388625);
	}

	private static void checkLexeme(
		BgDictionary dict, WordEntry lemma, WordEntry form
	) throws Exception {
		var byUid = dict.getWordsByGrammTypeId(40 << 23);
		for (var entry : new WordEntry[]{lemma, form}) {
			assertSame(entry, dict.getWordEntryById(entry.id));
			assertSame(entry, dict.getWords(entry.word)[0]);
			assertSame(entry, byUid.get(entry.grammLabelUid).ceiling(entry));
		}
		assertEquals(lemma.id, form.lemmaId);
		assertArrayEquals(new WordEntry[]{lemma}, dict.findLemmas(form.word));
		assertArrayEquals(new WordEntry[]{form}, dict.getLexemes(lemma.word)[0].forms);
	}
}
