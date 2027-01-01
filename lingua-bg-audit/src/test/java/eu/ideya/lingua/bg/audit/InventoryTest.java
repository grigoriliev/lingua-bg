package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.LexicalInventoryComparison.compare;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Failure;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Input;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Limits;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Metrics;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Options;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Reason;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Result;
import eu.ideya.lingua.bg.audit.StressCoverage.Fraction;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InventoryTest {
	@TempDir Path work;
	CollectionFixture f;

	@BeforeEach
	void setup() throws Exception {
		f = new CollectionFixture(work.resolve("tree"));
	}

	private Result result() throws Exception {
		return compare(f.load(), f.root);
	}

	private void fails(String code, Options options) {
		var error = assertThrows(Failure.class, () -> compare(f.load(), f.root, options));
		assertEquals(code, error.code());
		assertEquals(code, error.getMessage());
		assertNull(error.getCause());
		assertEquals(0, error.getSuppressed().length);
		assertEquals(0, error.getStackTrace().length);
	}

	@Test
	void roadmap() throws Exception {
		f.roadmap();
		var r = result();
		assertEquals(1, r.inputs().getLast().headers());
		var exact = new Metrics(5, 5, 2, 8, 3, 3, new Fraction(2, 8));
		var core = new Metrics(5, 5, 4, 6, 1, 1, new Fraction(4, 6));
		for (var pairs : List.of(r.sourcePairs(), r.familyPairs())) {
			assertEquals(2, pairs.size());
			assertEquals(exact, pairs.getFirst().metrics());
			assertEquals(core, pairs.getLast().metrics());
		}
	}

	@Test
	void unmarkedAndUnknown() throws Exception {
		f.words("a", " град \nград\nград", "unknown");
		assertTrue(result().sourcePairs().isEmpty());
		f.words("b", "град\nГрад", "unknown");
		var r = result();
		assertEquals(2, r.unresolvedInputs());
		assertEquals(0, r.knownFamilies());
		assertTrue(r.familyPairs().isEmpty());
		assertEquals(3, r.inputs().getFirst().roles().getFirst().counts().unmarked());
		var pairs = r.sourcePairs();
		assertEquals(new Metrics(2, 2, 1, 3, 1, 1, new Fraction(1, 3)), pairs.getFirst().metrics());
		assertEquals(new Metrics(1, 2, 1, 2, 0, 1, new Fraction(1, 2)), pairs.getLast().metrics());
	}

	@Test
	void emptyAndMissing() throws Exception {
		f.words("a", "ѝ", "first");
		f.words("b", "123", "second");
		f.words("c", "дом", "third");
		var r = result();
		assertEquals(Reason.EMPTY_UNION, r.sourcePairs().getFirst().reason());
		var empty = new Metrics(0, 0, 0, 0, 0, 0, null);
		assertEquals(empty, r.sourcePairs().getFirst().metrics());
		var one = new Metrics(0, 1, 0, 1, 0, 1, new Fraction(0, 1));
		assertEquals(one, r.sourcePairs().getLast().metrics());
		f.roles();
		var pairs = result().sourcePairs();
		assertEquals("lemma", pairs.getLast().role());
		assertEquals(1, pairs.getLast().metrics().intersection());
		assertEquals(Reason.MISSING_ROLE, pairs.get(pairs.size() - 3).reason());
		assertNull(pairs.get(pairs.size() - 3).metrics());
	}

	private List<Long> additions(Result r, int rule) {
		return r.inputs().stream()
			.map(i -> i.roles().getFirst().rules().get(rule).addedKeys()).toList();
	}

	@Test
	void editions() throws Exception {
		f.editions();
		var r = result();
		assertEquals(2, r.knownFamilies());
		var flags = List.of(true, false, false, true);
		assertEquals(flags, r.inputs().stream().map(Input::introducesFamily).toList());
		for (var input : r.inputs()) {
			assertEquals("Credit " + input.inputId(), input.credit());
			assertEquals(List.of("Local use"), input.notices());
		}
		for (var pair : r.familyPairs()) assertEquals(new Fraction(1, 2), pair.metrics().jaccard());
		var entries = f.collection.getAsJsonArray("inputs");
		entries.set(0, entries.set(2, entries.get(0)));
		var reordered = result();
		for (int i = 0; i < 2; i++) {
			assertEquals(List.of(1L, 0L, 1L, 0L), additions(r, i));
			assertEquals(List.of(2L, 0L, 0L, 0L), additions(reordered, i));
		}
		assertEquals(1, r.sourcePairs().get(2).metrics().rightOnly());
		assertEquals(1, reordered.sourcePairs().get(2).metrics().leftOnly());
	}

	@Test
	void emptyPairBudgetAndOverflow() throws Exception {
		for (int i = 0; i < 32; i++) f.words("a" + i, "", "group" + i);
		var limit = new Options(false, new Limits(1, 1, 1984, 1 << 20));
		assertEquals(992, compare(f.load(), f.root, limit).familyPairs().size());
		fails("LIMIT", new Options(false, new Limits(1, 1, 1983, 1 << 20)));
		var budget = new InventoryBudget(new Limits(1, 1, Long.MAX_VALUE, 1));
		budget.pairs(Long.MAX_VALUE);
		assertThrows(ArithmeticException.class, () -> budget.pairs(1));
	}

	@Test
	void wrappedLimitsAndLateDenial() throws Exception {
		f.roles();
		fails("LIMIT", new Options(false, new Limits(1, 100, 100, 10000)));
		var entry = f.form("denied", "град".getBytes(UTF_8), false);
		Files.delete(f.root.resolve("rows.private"));
		fails("PERMISSION_DENIED", Options.DEFAULT);
		f.authorize(entry, "one");
		var review = f.metadata(entry, "manifest");
		review.getAsJsonObject("permissions").addProperty("trace", false);
		f.pin(entry, "manifest", review);
		fails("PERMISSION_DENIED", new Options(true, Limits.DEFAULT));
	}

	@Test
	void exactRunBudgetsAndRepeatedUnknown() throws Exception {
		f.words("a", "а\nа", "unknown");
		// Two source, two running, five diagnostic buckets and five variants.
		var exact = new Options(false, new Limits(14, 28, 1, 4096));
		assertEquals(2, compare(f.load(), f.root, exact).inputs().getFirst()
			.roles().getFirst().counts().unmarked());
		fails("LIMIT", new Options(false, new Limits(13, 28, 1, 4096)));
		fails("LIMIT", new Options(false, new Limits(14, 27, 1, 4096)));
		f.words("b", "а\nа", "unknown");
		var r = result();
		assertEquals(2, r.unresolvedInputs());
		assertTrue(r.familyPairs().isEmpty());
		assertEquals(1, r.sourcePairs().getFirst().metrics().intersection());
	}

	@Test
	void multiTargetWidthAndLimit() throws Exception {
		var bytes = "form\ttag\nдом\tN\n".getBytes(UTF_8);
		var entry = f.features("a", bytes, false, "form", "tag");
		f.authorize(entry, "one");
		assertEquals(1, result().inputs().getFirst().headers());
		fails("LIMIT", new Options(false, new Limits(1, 100, 1, 4096)));
		var wide = "form\ttag\nдом\tN\t\n".getBytes(UTF_8);
		f.authorize(f.features("b", wide, false, "form", "tag"), "two");
		fails("RECORD_FAILED", Options.DEFAULT);
	}

	@Test
	void publication() throws Exception {
		f.roadmap();
		var stream = new ByteArrayInputStream(f.collection.toString().getBytes(UTF_8)) {
			@Override public void close() { throw new AssertionError(); }
		};
		var collection = SourceCollection.load(stream);
		var r = result();
		assertThrows(UnsupportedOperationException.class, () -> r.inputs().clear());
		var buffer = new ByteArrayOutputStream();
		InventoryJson.encode(r, Long.MAX_VALUE, buffer);
		var text = buffer.toString(UTF_8);
		for (var token : List.of("examples", "книга", "планина", "record", "position", "private")) {
			assertFalse(text.contains(token));
		}
		var exact = new Options(false, new Limits(1000, 10000, 4, buffer.size()));
		var shortByOne = new Options(false, new Limits(1000, 10000, 4, buffer.size() - 1));
		try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
			var ok = pool.submit(() -> compare(collection, f.root, exact));
			fails("LIMIT", shortByOne);
			assertEquals(r, ok.get());
		}
		Files.move(f.root.resolve("A.private"), work.resolve("moved"));
	}
}
