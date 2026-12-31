package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.SourceManifestTest.example;
import static eu.ideya.lingua.bg.audit.SourceManifestTest.load;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import eu.ideya.lingua.bg.audit.LemmaInventory.Candidate;
import eu.ideya.lingua.bg.audit.ScopeViolation.Reason;
import eu.ideya.lingua.bg.audit.UsagePolicy.Evidence;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScopeInventoryTest {
	private static final String SECRET = "private sentence id42 offset=931 order=2 link=xyz";
	private static final Iterable<Candidate> UNOPENED = () -> fail("opened before approval");

	private record Row(String language, String value) implements Candidate {
		public String lemma() {
			if (!"bg".equals(language)) {
				fail("excluded value accessed");
			}
			if (value == null) {
				throw new IllegalStateException(SECRET);
			}
			return value;
		}

		public String sentence() {
			return fail(SECRET);
		}
	}

	@Test
	void beforeAccess() throws Exception {
		var json = example("restricted");
		var m = load(json);
		for (var evidence : List.of(
			Evidence.RECORD_LINKS, new Evidence(true, false, false),
			new Evidence(false, true, false), new Evidence(false, false, true)
		)) {
			var error = assertThrows(ScopeViolation.class, () ->
				LemmaInventory.collect(m, m.identity(), "bg", evidence, 1, UNOPENED)
			);
			assertEquals(Reason.EVIDENCE_FORBIDDEN, error.reason());
		}
		var reviewed = load(example("reviewed"));
		assertThrows(ScopeViolation.class, () ->
			LemmaInventory.collect(
				reviewed, reviewed.identity(), "bg", Evidence.RECORD_LINKS, 1, UNOPENED
			)
		);
		for (var permission : List.of("process", "transform", "retain", "compare")) {
			var key = "\"" + permission + "\": ";
			var denied = load(json.replace(key + "true", key + "false"));
			var error = assertThrows(ScopeViolation.class, () ->
				LemmaInventory.collect(denied, m.identity(), "bg", Evidence.NONE, 1, UNOPENED)
			);
			assertEquals(Reason.PERMISSION_DENIED, error.reason());
		}
		assertThrows(ScopeViolation.class, () ->
			LemmaInventory.collect(m, m.identity(), "en", Evidence.NONE, 1, UNOPENED)
		);
	}

	@Test
	void permutations() throws Exception {
		var m = load(example("restricted"));
		var book = new Row("bg", "книга");
		var rows = List.of(
			book, new Row("en", SECRET), new Row(null, SECRET), new Row("bg", "дом"), book
		);
		for (var input : List.of(rows, rows.reversed())) {
			var result = LemmaInventory.collect(m, m.identity(), "bg", Evidence.NONE, 2, input);
			assertEquals(List.of("дом", "книга"), List.copyOf(result.lemmas()));
			assertThrows(UnsupportedOperationException.class, result.lemmas()::clear);
			assertEquals(m, result.authorization().manifest());
		}
	}

	@Test
	void partitionsDoNotRevealInsertionOrder() throws Exception {
		var m = load(example("restricted"));
		var rows = List.of("a", "b", "c", "d", "e").stream().map(s -> new Row("bg", s)).toList();
		assertEquals(partition(m, rows), partition(m, rows.reversed()));
	}

	private List<String> partition(SourceManifest m, List<Row> rows) throws ScopeViolation {
		var result = LemmaInventory.collect(m, m.identity(), "bg", Evidence.NONE, 5, rows);
		var prefix = new ArrayList<String>();
		var split = result.lemmas().spliterator().trySplit();
		if (split != null) {
			split.forEachRemaining(prefix::add);
		}
		return prefix;
	}

	@Test
	void noTransientOutput(@TempDir Path work) throws Exception {
		var m = load(example("restricted"));
		var out = System.out;
		var err = System.err;
		var temp = System.getProperty("java.io.tmpdir");
		var bytes = new ByteArrayOutputStream();
		try (
			var capture = new PrintStream(bytes);
			var watcher = work.getFileSystem().newWatchService()
		) {
			work.register(watcher, StandardWatchEventKinds.ENTRY_CREATE);
			System.setProperty("java.io.tmpdir", work.toString());
			System.setOut(capture);
			System.setErr(capture);
			var cases = Map.of(Reason.LIMIT, new Row("bg", SECRET),
				Reason.EXECUTION_FAILED, new Row("bg", null));
			for (var entry : cases.entrySet()) {
				var input = List.of(new Row("bg", "дом"), entry.getValue());
				var failure = assertThrows(ScopeViolation.class, () ->
					LemmaInventory.collect(m, m.identity(), "bg", Evidence.NONE, 1, input)
				);
				assertEquals(entry.getKey().name(), failure.getMessage());
				assertNull(failure.getCause());
				assertEquals(0, failure.getSuppressed().length);
				assertEquals(0, failure.getStackTrace().length);
			}
			assertEquals(0, bytes.size());
			assertNull(watcher.poll());
		} finally {
			System.setOut(out);
			System.setErr(err);
			System.setProperty("java.io.tmpdir", temp);
		}
	}
}
