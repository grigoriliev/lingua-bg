package eu.ideya.lingua.bg.audit;

import static java.nio.charset.StandardCharsets.UTF_8;

import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Limits;
import eu.ideya.lingua.bg.audit.LexicalInventoryComparison.Options;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

final class InventoryCommand {
	private InventoryCommand() {}

	static int run(String[] args) {
		if(
			(args.length != 5 && args.length != 6) ||
			!args[1].equals("--collection") ||
			!args[3].equals("--root") ||
			!LocalFiles.local(args[2]) ||
			!LocalFiles.local(args[4]) ||
			args.length == 6 && !args[5].equals("--examples")
		) {
			return usage();
		}
		try {
			var file = Path.of(args[2]);
			var root = Path.of(args[4]);
			LocalFiles.regular(file);
			SourceCollection collection;
			try (var stream = Files.newInputStream(file)) {
				collection = SourceCollection.load(stream);
			}
			var options = new Options(args.length == 6, Limits.DEFAULT);
			var result = LexicalInventoryComparison.compare(collection, root, options);
			try (var buffer = new ByteArrayOutputStream()) {
				InventoryJson.encode(result, options.limits().outputBytes(), buffer);
				buffer.writeTo(System.out);
			}
			return System.out.checkError() ? failure("OUTPUT_IO") : 0;
		} catch (InvalidPathException e) {
			return usage();
		} catch (SourceCollection.LoadException e) {
			return failure(e.reason().name());
		} catch (LexicalInventoryComparison.Failure e) {
			return failure(e.code());
		} catch (IOException | RuntimeException e) {
			return failure("INPUT_IO");
		}
	}

	private static int usage() {
		var line = "Usage: lingua-bg-audit inventory --collection FILE --root DIR [--examples]\n";
		System.err.writeBytes(line.getBytes(UTF_8));
		return 2;
	}

	private static int failure(String code) {
		var line = "{\"schemaVersion\":1,\"code\":\"" + code + "\"}\n";
		System.err.writeBytes(line.getBytes(UTF_8));
		return 1;
	}
}
