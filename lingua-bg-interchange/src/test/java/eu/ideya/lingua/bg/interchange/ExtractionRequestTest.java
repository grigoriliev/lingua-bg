package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.TextFormats.TEXT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.interchange.ExtractionRequest.Codec;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExtractionRequestTest {
	private final ResourceSource missing = new ResourceSource(Path.of("absent"));
	private final ExtractionDeclaration labels = new ExtractionDeclaration("demo", "copy");

	@Test
	void reportingIsOptIn() {
		assertEquals(Mode.SUMMARY, new ExtractionRequest<>(missing, TEXT, TEXT, labels).mode());
		var codec = new Codec<>(TEXT);
		var request = new ExtractionRequest<>(
			missing, ContainerOptions.DEFAULT, codec, codec, labels, Mode.RECORDS
		);
		assertEquals(Mode.RECORDS, request.mode());
	}

	@Test
	void rejectSensitiveOrInvalidLabels() {
		for(var bad : List.of("", "a/b", ".a", "a b", "ѝ", "a".repeat(129))) {
			assertThrows(IllegalArgumentException.class, () -> new ExtractionDeclaration(bad, "x"));
		}
		assertThrows(IllegalArgumentException.class, () ->
			new ExtractionDeclaration("a", null, null, null, "b", null, "A".repeat(64), null)
		);
	}

	@Test
	void validateBeforeOpeningMissingSource() {
		var data = new ByteArrayOutputStream();
		var report = new ByteArrayOutputStream();
		var wrong = new ResourceFormat<>("csv", String.class);
		var unknown = new ResourceFormat<>("custom", String.class);
		for(var request : List.of(
			new ExtractionRequest<>(missing, TEXT, wrong, labels),
			new ExtractionRequest<>(missing, unknown, TEXT, labels)
		)) {
			assertThrows(IllegalArgumentException.class, () ->
				Extraction.run(request, (v, out) -> out.accept(v), data, report)
			);
		}
		var valid = new ExtractionRequest<>(missing, TEXT, TEXT, labels);
		assertThrows(IllegalArgumentException.class, () ->
			Extraction.run(valid, (v, out) -> out.accept(v), data, data)
		);
		assertEquals(0, data.size() + report.size());
	}
}
