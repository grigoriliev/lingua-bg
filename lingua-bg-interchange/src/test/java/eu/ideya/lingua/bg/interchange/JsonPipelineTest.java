package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.interchange.ArchiveTest.Item;
import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JsonPipelineTest {
	@TempDir Path dir;
	private final ByteArrayOutputStream output = new ByteArrayOutputStream();

	private Item member(String content) throws IOException {
		return new Item("data.gz", CompressionTest.compress("gzip", content.getBytes(UTF_8)));
	}

	private void transfer(Item last) throws IOException {
		byte[] archive = ArchiveTest.tar(member("\"и\"\n\"ѝ\""), last);
		var source = new ResourceSource(Files.write(dir.resolve("input.tar"), archive));
		var selection = new ContainerOptions(
			ContainerOptions.Mode.AUTO, 8, 100, 100000, List.of("data.gz")
		);
		var options = new JsonFormatOptions(JsonFormatOptions.Mode.ARRAY_ELEMENTS, 4, 1);
		var lines = JsonFormats.registry().reader(JsonFormats.JSONL).orElseThrow();
		var array = JsonFormats.registry(options).streamingWriter(JsonFormats.JSON).orElseThrow();
		RecordProducer<JsonValue> producer = emit ->
			source.visit(selection, (location, bytes) -> lines.read(bytes, emit));
		RecordPipeline.run(producer, array, output);
	}

	@Test
	void repeatedMembers() throws IOException {
		transfer(member("\"и\"\n"));
		assertEquals("[\"и\",\"ѝ\",\"и\"]", output.toString(UTF_8));
	}

	@Test
	void independentPositions() {
		var input = assertThrows(RecordFormatException.class, () -> transfer(member("bad")));
		assertEquals("jsonl", input.formatId());
		assertEquals(1, input.recordNumber());
		assertEquals(Reason.SYNTAX, input.reason());
		assertEquals("[\"и\",\"ѝ\"", output.toString(UTF_8));
		output.reset();
		var error = assertThrows(RecordFormatException.class, () -> transfer(member("\"ии\"")));
		assertEquals("json", error.formatId());
		assertEquals(3, error.recordNumber());
		assertEquals(Reason.LIMIT, error.reason());
		assertEquals("[\"и\",\"ѝ\"", output.toString(UTF_8));
	}

	@Test
	void lateTraversalFailure() {
		assertThrows(IOException.class, () -> transfer(new Item("../unsafe")));
		assertEquals("[\"и\",\"ѝ\"", output.toString(UTF_8));
	}
}
