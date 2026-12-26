package eu.ideya.lingua.bg.core;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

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

	@Test
	void restoringDoesNotAdvanceEntryCounter(@TempDir Path temp) throws Exception {
		assertEquals("written 1 2", probe(temp, "write"));
		assertEquals("restored 1 allocated 1", probe(temp, "read"));
	}

	private String probe(Path temp, String mode) throws Exception {
		Path java = Path.of(System.getProperty("java.home"), "bin", "java");
		// Surefire separates the patched test classes from the production modules.
		String cp = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
		String modules = System.getProperty("jdk.module.path");
		if (modules != null) cp += File.pathSeparator + modules;
		Path output = temp.resolve(mode + ".log");
		var process = new ProcessBuilder(java.toString(), "-Xmx64m", "-cp", cp, SnapshotProbe.class.getName(),
			mode, temp.resolve("snapshot.ser").toString())
			.redirectErrorStream(true).redirectOutput(output.toFile()).start();
		try {
			assertTrue(process.waitFor(60, TimeUnit.SECONDS), mode + " probe timed out");
			String result = Files.readString(output).strip();
			assertEquals(0, process.exitValue(), result);
			return result;
		} finally {
			if (process.isAlive()) process.destroyForcibly();
		}
	}
}
