package eu.ideya.lingua.bg.core;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PersistenceTest {
	@TempDir Path temp;
	private final BgDictionary dict = new BgDictionary();

	private byte[] fixture(String name) throws Exception {
		try (var stream = getClass().getResourceAsStream("/" + name)) {
			assertNotNull(stream, name);
			return stream.readAllBytes();
		}
	}

	@Test
	void exactUtf8Layout() throws Exception {
		Path file = temp.resolve("export.txt");
		dict.exportToFile(file.toString());
		assertArrayEquals(fixture("empty.txt"), Files.readAllBytes(file));
		var book = dict.addWord("книга", 335544338, -1);
		dict.addWord("книги", 335544354, book.id);
		dict.exportToFile(file.toString());
		assertArrayEquals(
			"\nкнига\n335544338\nкниги\n335544354\n".getBytes(UTF_8), Files.readAllBytes(file)
		);
		var forest = dict.addWord("гора", 335544338, -1);
		dict.addWord("гори", 335544354, forest.id);
		dict.exportToFile(file.toString());
		assertArrayEquals(fixture("dictionary.txt"), Files.readAllBytes(file));
	}

	@Test
	void importAppendsAndRetainsDuplicateForms() throws Exception {
		var city = dict.addWord("град", 8388625, -1);
		var input = new TrackedInput("\nкнига\n335544338\nкниги\n335544354\nкниги\n335544354\n");
		dict.importFromStream(input);
		assertTrue(input.closed);
		assertSame(city, dict.getLemmas("град")[0]);
		assertEquals(3, dict.size());
		assertEquals(4, dict.getTokenCount());
		var book = dict.getLemmas("книга")[0];
		var forms = dict.getLexemes("книга")[0].forms;
		assertEquals(2, forms.length);
		assertTrue(city.id < book.id && book.id < forms[0].id && forms[0].id < forms[1].id);
		for (var form : forms) {
			assertEquals("книги", form.word);
			assertEquals(335544354, form.grammLabelUid);
			assertEquals(book.id, form.lemmaId);
		}
	}

	@Test
	void truncatedFormLeavesCompletedLemma() throws Exception {
		var input = new TrackedInput("\nкнига\n335544338\nкниги\n");
		dict.importFromStream(input);
		assertTrue(input.closed);
		assertEquals(1, dict.getTokenCount());
		assertEquals(0, dict.getLexemes("книга")[0].forms.length);
	}

	@Test
	void invalidUidPropagatesAfterPartialImport() {
		var input = new TrackedInput("\nкнига\n335544338\nкниги\ninvalid\n");
		assertThrows(NumberFormatException.class, () -> dict.importFromStream(input));
		assertTrue(input.closed);
		assertEquals(1, dict.getTokenCount());
		assertEquals(1, dict.getLemmas("книга").length);
	}

	@Test
	void ambiguousVerbRoundTrip() throws Exception {
		var original = dict.addWord("видя", 1518603920, -1);
		dict.addWord("видя", 1518866192, original.id);
		dict.addWord("видя", 1518866320, original.id);
		Path file = temp.resolve("verb.txt");
		dict.exportToFile(file.toString());
		assertEquals(
			"\nвидя\n1518603920\nвидя\n1518866192\nвидя\n1518866320\n", Files.readString(file)
		);

		var restored = new BgDictionary();
		restored.importFromFile(file.toString());
		assertEquals(1, restored.size());
		assertEquals(3, restored.getTokenCount());
		var lemma = restored.getLemmas("видя")[0];
		assertNotEquals(original.id, lemma.id);
		assertEquals(1518603920, lemma.grammLabelUid);
		assertArrayEquals(new WordEntry[]{lemma}, restored.findLemmas("видя"));
		var forms = restored.getLexemes("видя")[0].forms;
		assertEquals(2, forms.length);
		assertEquals(1518866192, forms[0].grammLabelUid);
		assertEquals(1518866320, forms[1].grammLabelUid);
		for (var form : forms) assertEquals(lemma.id, form.lemmaId);
	}

	@Test
	void trustedSnapshot() throws Exception {
		Path file = Files.write(temp.resolve("baseline.ser"), fixture("dictionary.ser"));
		checkSnapshot(file, 1, 2);
	}

	@Test
	void freshSnapshot() throws Exception {
		var book = dict.addWord("книга", 335544338, -1);
		var form = dict.addWord("книги", 335544354, book.id);
		Path file = temp.resolve("fresh.ser");
		dict.writeToFile(file.toString());
		checkSnapshot(file, book.id, form.id);
	}

	private void checkSnapshot(Path file, int lemmaId, int formId) throws Exception {
		var restored = new BgDictionary();
		restored.addWord("град", 8388625, -1);
		restored.readFromFile(file.toString());
		assertEquals(0, restored.getLemmas("град").length);
		assertTrue(restored.getWordsByGrammTypeId(1 << 23).isEmpty());
		assertEquals(2, restored.size());
		assertEquals(2, restored.getTokenCount());
		var book = restored.getWordEntryById(lemmaId);
		var form = restored.getWordEntryById(formId);
		assertSame(book, restored.getLemmas("книга")[0]);
		assertSame(form, restored.getWords("книги")[0]);
		assertEquals(335544338, book.grammLabelUid);
		assertEquals(335544354, form.grammLabelUid);
		var byUid = restored.getWordsByGrammTypeId(40 << 23);
		assertSame(book, byUid.get(335544338).first());
		assertSame(form, byUid.get(335544354).first());
		assertEquals(lemmaId, form.lemmaId);
		assertArrayEquals(new WordEntry[]{book}, restored.findLemmas("книги"));
		assertArrayEquals(new WordEntry[]{form}, restored.getLexemes("книга")[0].forms);
	}

	@Test
	void appendAfterRestoreInFreshJvm() throws Exception {
		probe("write");
		probe("read");
	}

	@Test
	void restoreUsesHighestIdAcrossGaps() throws Exception {
		probe("writeSparse");
		probe("readSparse");
	}

	@Test
	void restoreKeepsHigherCounter() throws Exception {
		probe("write");
		probe("readAfterTwelve");
	}

	@Test
	void emptyRestoreKeepsCounter() throws Exception {
		probe("readEmpty");
	}

	private void probe(String mode) throws Exception {
		Path java = Path.of(System.getProperty("java.home"), "bin", "java");
		// Surefire separates the patched test classes from the production modules.
		String cp = System.getProperty(
			"surefire.test.class.path", System.getProperty("java.class.path")
		);
		String modules = System.getProperty("jdk.module.path");
		if (modules != null) cp += File.pathSeparator + modules;
		Path output = temp.resolve(mode + ".log");
		var process = new ProcessBuilder(
			java.toString(),
			"-Xmx64m",
			"-cp",
			cp,
			SnapshotProbe.class.getName(),
			mode,
			temp.resolve("snapshot.ser").toString()
		)
			.redirectErrorStream(true).redirectOutput(output.toFile()).start();
		try {
			assertTrue(process.waitFor(60, TimeUnit.SECONDS), mode + " probe timed out");
			String result = Files.readString(output).strip();
			assertEquals(0, process.exitValue(), result);
		} finally {
			if (process.isAlive()) process.destroyForcibly();
		}
	}
}
