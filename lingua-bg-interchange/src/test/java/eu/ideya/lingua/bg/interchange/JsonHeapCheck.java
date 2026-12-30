package eu.ideya.lingua.bg.interchange;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Standalone fixed-heap probe. See DEVELOPMENT.md. */
public class JsonHeapCheck {
	private static final int COUNT = 32_000;

	public static void main(String[] args) throws IOException {
		check(false);
		check(true);
	}

	private static void check(boolean array) throws IOException {
		var formats = JsonFormats.registry(
			new JsonFormatOptions(JsonFormatOptions.Mode.ARRAY_ELEMENTS, 2048, 1)
		);
		var reader = formats.reader(array ? JsonFormats.JSON : JsonFormats.JSONL).orElseThrow();
		var writer = formats.streamingWriter(JsonFormats.JSONL).orElseThrow();
		var output = new OutputStream() {
			int lines;

			@Override
			public void write(int b) {
				if(b == '\n') lines++;
			}
		};
		String token = "\"" + "a".repeat(1024) + "\"";
		var input = new InputStream() {
			int record;
			int index = array ? -1 : 0;

			@Override
			public int read() {
				if(index == -1) {
					index++;
					return '[';
				}
				if(record == COUNT) return -1;
				if(index == 0 && output.lines != record) throw new AssertionError();
				if(index < token.length()) return token.charAt(index++);
				index = 0;
				record++;
				if(!array) return '\n';
				return record == COUNT ? ']' : ',';
			}
		};
		RecordPipeline.run(emit -> reader.read(input, emit), writer, output);
		if(output.lines != COUNT) throw new AssertionError();
		System.out.println(output.lines);
	}
}
