package eu.ideya.lingua.bg.interchange;

import eu.ideya.lingua.bg.interchange.ExtractionRequest.Codec;
import eu.ideya.lingua.bg.interchange.ExtractionRequest.Mode;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;

public class ExtractionHeapCheck {
	private static final int COUNT = 32000;

	private static final class Lines extends OutputStream {
		int lines;

		@Override
		public void write(int value) {
			if(value == '\n') lines++;
		}
	}

	public static void main(String[] args) throws IOException {
		var path = Files.createTempFile("extraction", ".txt");
		try {
			try(var file = Files.newBufferedWriter(path)) {
				String padding = "a".repeat(1024);
				for(int i = 0; i < COUNT; i++) file.write(i + padding + "\n");
			}
			for(var mode : Mode.values()) probe(path, mode);
		} finally {
			Files.delete(path);
		}
	}

	private static void probe(Path path, Mode mode) throws IOException {
		var codec = new Codec<>(TextFormats.TEXT);
		var request = new ExtractionRequest<>(
			new ResourceSource(path),
			ContainerOptions.DEFAULT,
			codec,
			codec,
			new ExtractionDeclaration("generated", "copy"),
			mode
		);
		var report = new Lines();
		var data = new Lines();
		var result = Extraction.run(request, (v, out) -> {
			int expected = mode == Mode.RECORDS ? 3 + data.lines : 2;
			if(report.lines != expected || !v.startsWith(data.lines + "a")) {
				throw new AssertionError("Delayed or unordered delivery");
			}
			out.accept(v);
		}, data, report);
		if(
			data.lines != COUNT ||
			report.lines != (mode == Mode.RECORDS ? COUNT + 4 : 3) ||
			result.payloads() != 1 ||
			result.decoded() != COUNT ||
			result.completed() != COUNT ||
			result.filtered() != 0 ||
			result.accepted() != COUNT ||
			!result.inputSha256().equals(result.outputSha256())
		) {
			throw new AssertionError(result);
		}
		System.out.println(mode + " " + data.lines);
	}
}
