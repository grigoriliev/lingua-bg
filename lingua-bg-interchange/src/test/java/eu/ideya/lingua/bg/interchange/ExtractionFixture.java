package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.JsonObject;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Codec;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import org.junit.jupiter.api.io.TempDir;

abstract class ExtractionFixture {
	static final ExtractionDeclaration COPY = new ExtractionDeclaration("demo", "copy");
	static final Codec<JsonValue> ARRAY = new Codec<>(
		JsonFormats.JSON,
		TextFormatOptions.DEFAULT,
		new JsonFormatOptions(JsonFormatOptions.Mode.ARRAY_ELEMENTS, 1024, 8)
	);

	@TempDir Path dir;
	final Destination data = new Destination();
	final Destination report = new Destination();

	static class Destination extends ByteArrayOutputStream {
		@Override
		public void flush() {
			throw new AssertionError("Unexpected flush");
		}

		@Override
		public void close() {
			throw new AssertionError("Unexpected close");
		}

		String text() {
			return toString(UTF_8);
		}
	}

	ResourceSource file(byte[] bytes) throws IOException {
		return new ResourceSource(Files.write(dir.resolve("privateRoot"), bytes));
	}

	ResourceSource file(String text) throws IOException {
		return file(text.getBytes(UTF_8));
	}

	<I, O> ExtractionRequest<I, O> records(
		ResourceSource source, ResourceFormat<I> input, ResourceFormat<O> output
	) {
		return new ExtractionRequest<>(
			source,
			ContainerOptions.DEFAULT,
			new Codec<>(input),
			new Codec<>(output),
			COPY,
			Mode.RECORDS
		);
	}

	List<JsonObject> events() {
		return ReportCheck.parse(report.text());
	}

	static String digest(byte[] bytes) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
		} catch(NoSuchAlgorithmException error) {
			throw new AssertionError(error);
		}
	}
}
