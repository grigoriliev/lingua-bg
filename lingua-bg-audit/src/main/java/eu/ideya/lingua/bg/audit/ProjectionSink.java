package eu.ideya.lingua.bg.audit;

import eu.ideya.lingua.bg.interchange.JsonFormatOptions;
import eu.ideya.lingua.bg.interchange.JsonFormats;
import eu.ideya.lingua.bg.interchange.JsonValue;
import eu.ideya.lingua.bg.interchange.ResourceReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Map;
import java.util.function.Consumer;

/** Frame bytes before strict decoding, even when writes split a UTF-8 character. */
final class ProjectionSink extends OutputStream {
	private static final ResourceReader<JsonValue> READER =
		JsonFormats.registry().reader(JsonFormats.JSON).orElseThrow();

	private final Consumer<Map<String, JsonValue>> consumer;
	private ByteArrayOutputStream line = new ByteArrayOutputStream();
	long bytesWritten;

	ProjectionSink(Consumer<Map<String, JsonValue>> consumer) {
		this.consumer = consumer;
	}

	@Override
	public void write(int value) throws IOException {
		write(new byte[] {(byte) value}, 0, 1);
	}

	@Override
	public void write(byte[] bytes, int offset, int length) throws IOException {
		if (line == null) throw new IOException();
		bytesWritten = Math.addExact(bytesWritten, length);
		int end = offset + length;
		while (offset < end) {
			int next = offset;
			while (next < end && bytes[next] != '\n') next++;
			if (next - offset > JsonFormatOptions.DEFAULT.maxRecordBytes() - line.size()) {
				throw new IOException();
			}
			line.write(bytes, offset, next - offset);
			if (next == end) return;
			var input = new ByteArrayInputStream(line.toByteArray());
			line.reset();
			READER.read(input, value -> consumer.accept(((JsonValue.ObjectValue) value).members()));
			offset = next + 1;
		}
	}

	@Override
	public void close() throws IOException {
		boolean partial = line != null && line.size() != 0;
		line = null;
		if (partial) throw new IOException();
	}
}
