package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.ContainerOptions.DEFAULT;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.interchange.ArchiveTest.Item;
import eu.ideya.lingua.bg.interchange.ContainerOptions.Mode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TextSourceTest {
	private static final ContainerOptions SELECT = new ContainerOptions(
		Mode.AUTO, 2, 4, 1024, List.of("words")
	);
	private static final byte[] DATA = "\uFEFFа\tб".getBytes(UTF_8);
	private static final Item WORDS = new Item("words", DATA);
	private final ResourceReader<DelimitedRow> reader = TextFormats.registry(
		new TextFormatOptions(true, 5, 2)
	).reader(TextFormats.TSV).orElseThrow();

	private record Located(ResourceLocation location, DelimitedRow row) {}

	@Test
	void oneReaderAcrossPayloads(@TempDir Path dir) throws Exception {
		var plain = Files.write(dir.resolve("plain"), DATA);
		var gzip = Files.write(dir.resolve("gzip"), CompressionTest.compress("gzip", DATA));
		var other = new Item("other", new byte[] {-1});
		var tar = Files.write(dir.resolve("tar"), ArchiveTest.tar(WORDS, other, WORDS));
		var received = new ArrayList<Located>();
		ResourceVisitor visitor = (where, bytes) ->
			reader.read(bytes, row -> received.add(new Located(where, row)));
		new ResourceSource(plain).visit(DEFAULT, visitor);
		new ResourceSource(gzip).visit(DEFAULT, visitor);
		new ResourceSource(tar).visit(SELECT, visitor);
		assertEquals(4, received.size());
		for(var item : received) assertEquals(List.of("а", "б"), item.row.fields());
		assertEquals("plain", received.get(0).location.chain());
		assertEquals("gzip", received.get(1).location.chain());
		assertEquals(1, received.get(2).location.steps().getFirst().position());
		assertEquals(3, received.get(3).location.steps().getFirst().position());
	}

	@Test
	void malformedSecondPayloadStopsTraversal(@TempDir Path dir) throws Exception {
		var bad = new Item("words", new byte[] {-1});
		var file = Files.write(dir.resolve("tar"), ArchiveTest.tar(WORDS, bad, WORDS));
		var seen = new ArrayList<ResourceLocation>();
		var received = new ArrayList<Located>();
		ResourceVisitor visitor = (where, bytes) -> {
			seen.add(where);
			reader.read(bytes, row -> received.add(new Located(where, row)));
		};
		var source = new ResourceSource(file);
		var error = assertThrows(RecordFormatException.class, () -> source.visit(SELECT, visitor));
		assertEquals("tsv record 1: ENCODING", error.getMessage());
		assertEquals(2, seen.size());
		var expected = new Located(seen.getFirst(), new DelimitedRow(List.of("а", "б")));
		assertEquals(List.of(expected), received);

		var plain = Files.write(dir.resolve("plain"), DATA);
		new ResourceSource(plain).visit(DEFAULT, visitor);
		assertEquals(2, received.size());
	}
}
