package eu.ideya.lingua.bg.interchange;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import eu.ideya.lingua.bg.interchange.ResourceRegistry.Descriptor;
import java.util.List;
import org.junit.jupiter.api.Test;

class ResourceRegistryTest {
	private static final ResourceFormat<String> ALPHA = new ResourceFormat<>("alpha", String.class);
	private static final ResourceFormat<String> ZETA = new ResourceFormat<>("zeta", String.class);
	private static final ResourceReader<String> READER = (in, sink) -> fail();
	private static final ResourceWriter<String> WRITER = (records, out) -> fail();

	@Test
	void mergesDirectionsInSortedImmutableSnapshots() {
		var builder = ResourceRegistry.builder()
			.registerWriter(ZETA, WRITER)
			.registerReader(ALPHA, READER);
		var before = builder.build();
		var registry = builder.registerWriter(new ResourceFormat<>("alpha", String.class), WRITER)
			.build();

		var zeta = new Descriptor("zeta", String.class, false, true);
		assertEquals(
			List.of(new Descriptor("alpha", String.class, true, true), zeta), registry.formats()
		);
		assertEquals(
			List.of(new Descriptor("alpha", String.class, true, false), zeta), before.formats()
		);
		assertThrows(UnsupportedOperationException.class, () -> registry.formats().clear());
		assertSame(READER, registry.reader(ALPHA).orElseThrow());
		assertSame(WRITER, registry.writer(ALPHA).orElseThrow());
		assertSame(WRITER, registry.writer(ZETA).orElseThrow());
		assertTrue(before.writer(ALPHA).isEmpty());
		assertTrue(registry.reader(ZETA).isEmpty());

		var both = builder.registerReader(ZETA, READER).build();
		assertSame(READER, both.reader(ZETA).orElseThrow());
		assertSame(WRITER, both.writer(ZETA).orElseThrow());
	}

	@Test
	void needsExactIdentifierAndClass() {
		var registry = ResourceRegistry.builder()
			.registerReader(ALPHA, READER)
			.registerWriter(ALPHA, WRITER)
			.build();
		var wrong = new ResourceFormat<>("alpha", Object.class);
		assertTrue(registry.reader(wrong).isEmpty());
		assertTrue(registry.writer(wrong).isEmpty());
		assertTrue(registry.reader(ZETA).isEmpty());
		assertTrue(registry.writer(ZETA).isEmpty());
	}

	@Test
	void rejectsConflictsBeforeMutation() {
		var builder = ResourceRegistry.builder()
			.registerReader(ALPHA, READER)
			.registerWriter(ZETA, WRITER);
		var before = builder.build();
		for(String id : List.of("", "A", "1a", "-a", "a_b", "и", "a ", "a\n")) {
			assertThrows(IllegalArgumentException.class, () ->
				builder.registerReader(new ResourceFormat<>(id, String.class), READER)
			);
		}
		assertThrows(
			IllegalArgumentException.class, () -> builder.registerReader(ALPHA, (i, s) -> {})
		);
		assertThrows(
			IllegalArgumentException.class, () -> builder.registerWriter(ZETA, (r, o) -> {})
		);
		var wrong = new ResourceFormat<>("alpha", Integer.class);
		assertThrows(
			IllegalArgumentException.class, () -> builder.registerWriter(wrong, (r, o) -> {})
		);
		var after = builder.build();
		assertEquals(before.formats(), after.formats());
		assertSame(READER, after.reader(ALPHA).orElseThrow());
		assertSame(WRITER, after.writer(ZETA).orElseThrow());
	}

	@Test
	void streamingLookupSharesWriterSlotAndSnapshot() {
		StreamingResourceWriter<String> streaming = out -> fail("Opened during lookup");
		var builder = ResourceRegistry.builder()
			.registerWriter(ZETA, WRITER)
			.registerReader(ALPHA, READER);
		var before = builder.build();
		var registry = builder.registerWriter(ALPHA, streaming).build();
		assertTrue(before.streamingWriter(ALPHA).isEmpty());
		assertTrue(registry.streamingWriter(ZETA).isEmpty());
		assertSame(WRITER, registry.writer(ZETA).orElseThrow());
		assertTrue(registry.streamingWriter(new ResourceFormat<>("beta", String.class)).isEmpty());
		assertTrue(registry.streamingWriter(new ResourceFormat<>("alpha", Object.class)).isEmpty());
		assertSame(streaming, registry.writer(ALPHA).orElseThrow());
		assertSame(streaming, registry.streamingWriter(ALPHA).orElseThrow());
		assertThrows(IllegalArgumentException.class, () -> builder.registerWriter(ALPHA, WRITER));
		assertThrows(
			IllegalArgumentException.class, () -> builder.registerWriter(ALPHA, streaming)
		);
		assertThrows(IllegalArgumentException.class, () -> builder.registerWriter(ZETA, streaming));
		assertSame(streaming, builder.build().streamingWriter(ALPHA).orElseThrow());
		assertSame(WRITER, builder.build().writer(ZETA).orElseThrow());
		var alpha = new Descriptor("alpha", String.class, true, true);
		var zeta = new Descriptor("zeta", String.class, false, true);
		assertEquals(List.of(alpha, zeta), registry.formats());
	}
}
