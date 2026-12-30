package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.TextFormats.CSV;
import static eu.ideya.lingua.bg.interchange.TextFormats.TSV;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.interchange.ArchiveTest.Item;
import eu.ideya.lingua.bg.interchange.ContainerOptions.Mode;
import eu.ideya.lingua.bg.interchange.RecordSessionTest.Trailer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ArchivePipelineTest {
	@TempDir Path dir;
	private final ContainerOptions select = new ContainerOptions(
		Mode.AUTO, 2, 4, 1024, List.of("words")
	);
	private final ByteArrayOutputStream output = new ByteArrayOutputStream();
	private final ResourceRegistry formats = TextFormats.registry();
	private final ResourceReader<DelimitedRow> reader = formats.reader(TSV).orElseThrow();

	private Item words(String text) {
		return new Item("words", text.getBytes(UTF_8));
	}

	private ResourceSource archive(Item... items) throws IOException {
		return new ResourceSource(Files.write(dir.resolve("rows.tar"), ArchiveTest.tar(items)));
	}

	private RecordProducer<DelimitedRow> rows(ResourceSource source) {
		return emit -> source.visit(select, (where, bytes) -> reader.read(bytes, emit));
	}

	@Test
	void oneOutputAcrossDuplicateNames() throws IOException {
		var source = archive(words("а\tб"), new Item("skip"), words("в\tг\n"));
		RecordPipeline.run(rows(source), formats.streamingWriter(CSV).orElseThrow(), output);
		assertEquals("а,б\nв,г\n", output.toString(UTF_8));
	}

	@Test
	void outputNumbersContinueAcrossPayloads() throws IOException {
		var source = archive(words("а\nб"), words("в,г"));
		var limited = TextFormats.registry(new TextFormatOptions(false, 5, 2));
		var writer = limited.streamingWriter(CSV).orElseThrow();
		var error = assertThrows(RecordFormatException.class, () ->
			RecordPipeline.run(rows(source), writer, output)
		);
		assertEquals("csv record 3: LIMIT", error.getMessage());
		assertEquals("а\nб\n", output.toString(UTF_8));
	}

	@Test
	void inputNumbersRestartPerPayload() throws IOException {
		var source = archive(words("а\nб"), new Item("words", new byte[] {-1}));
		var writer = formats.streamingWriter(CSV).orElseThrow();
		var error = assertThrows(RecordFormatException.class, () ->
			RecordPipeline.run(rows(source), writer, output)
		);
		assertEquals("tsv record 1: ENCODING", error.getMessage());
		assertEquals("а\nб\n", output.toString(UTF_8));
	}

	@Test
	void unselectedMemberFailureAbandonsOutput() throws IOException {
		var source = archive(words("а"), new Item("skip", new byte[1024]));
		var session = new Trailer(output);
		var producer = new RecordProducer<String>() {
			InputStream borrowed;
			IOException failure;

			@Override
			public void produce(RecordConsumer<? super String> emit) throws IOException {
				try {
					source.visit(select, (where, bytes) -> {
						borrowed = bytes;
						reader.read(bytes, row -> emit.accept(row.fields().getFirst()));
					});
				} catch(IOException error) {
					failure = error;
					throw error;
				}
			}
		};
		var error = assertThrows(IOException.class, () ->
			RecordPipeline.run(producer, out -> session, output)
		);
		assertSame(producer.failure, error);
		assertEquals("Expanded byte limit exceeded", error.getMessage());
		assertThrows(IOException.class, producer.borrowed::read);
		assertEquals("а", output.toString(UTF_8));
		assertEquals(0, session.finishes);
		assertEquals(1, session.releases);
	}
}
