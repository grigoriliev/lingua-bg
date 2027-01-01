package eu.ideya.lingua.bg.audit;

import static eu.ideya.lingua.bg.audit.ManifestChecks.require;
import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import eu.ideya.lingua.bg.audit.SourceVerification.Receipt;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

/** Stream both files in input order. Retain one lookahead row regardless of payload count. */
final class BundleCheck implements AutoCloseable {
	private final BufferedReader reader;
	private long lines;

	private BundleCheck(Path file) throws IOException {
		LocalFiles.regular(file);
		reader = Files.newBufferedReader(file, UTF_8);
	}

	@Override
	public void close() throws IOException {
		reader.close();
	}

	private JsonObject next() throws IOException {
		var text = new StringBuilder();
		while (true) {
			int ch = reader.read();
			if (ch < 0 && text.isEmpty()) return null;
			if (ch == '\n') break;
			require(ch >= 0 && text.length() < 2 * ManifestLoader.MAX_BYTES);
			text.append((char) ch);
		}
		var line = text.toString();
		ManifestLoader.parse(line); // Strict framing, duplicate keys and nesting bound.
		var json = JsonParser.parseString(line).getAsJsonObject();
		require(json.toString().contentEquals(text));
		require(json.get("schemaVersion").toString().equals("1"));
		lines++;
		return json;
	}

	private JsonObject event(Receipt receipt, String type) throws IOException {
		var row = next();
		require(row.get("event").getAsString().equals(type));
		require(row.get("attempt").getAsString().equals(receipt.attemptId().toString()));
		require(row.get("sequence").toString().equals(Long.toString(lines)));
		return row;
	}

	static Receipt read(Path run) throws IOException {
		var file = run.resolve("complete.json");
		Receipt receipt;
		try (var input = new BundleCheck(file)) {
			var json = input.next();
			receipt = new Receipt(
				UUID.fromString(json.get("attempt").getAsString()),
				json.get("collectionSha256").getAsString(),
				json.get("inputs").getAsInt(),
				json.get("payloads").getAsLong(),
				json.get("inventoryBytes").getAsLong(),
				json.get("inventorySha256").getAsString(),
				json.get("reportEvents").getAsLong(),
				json.get("reportBytes").getAsLong(),
				json.get("reportSha256").getAsString()
			);
			require(input.next() == null && receipt.json().toString().equals(json.toString()));
		}
		validate(run, file, receipt);
		return receipt;
	}

	static void validate(Path run, Path file, Receipt receipt) throws IOException {
		var inventory = run.resolve("inventory.jsonl");
		var report = run.resolve("report.jsonl");
		require(Files.readString(file).equals(receipt.json() + "\n"));
		require(receipt.inputs() > 0 && receipt.inputs() <= ManifestLoader.MAX_BYTES / 64);
		require(receipt.collectionSha256().matches("[0-9a-f]{64}"));
		try (var data = new BundleCheck(inventory); var log = new BundleCheck(report)) {
			var start = log.event(receipt, "start");
			require(start.get("collectionSha256").getAsString().equals(receipt.collectionSha256()));
			var ids = new HashSet<String>();
			var row = data.next();
			for (int i = 0; i < receipt.inputs(); i++) {
				var settings = log.event(receipt, "settings");
				var measured = log.event(receipt, "verified");
				var id = settings.get("input").getAsString();
				var digest = settings.get("expectedSha256").getAsString();
				require(ids.add(id) && measured.get("input").getAsString().equals(id));
				require(measured.get("sha256").getAsString().equals(digest));
				require(measured.get("bytes").getAsLong() >= 0 && digest.matches("[0-9a-f]{64}"));
				do {
					require(row.get("input").getAsString().equals(id));
					require(row.get("artifactSha256").getAsString().equals(digest));
					require(row.get("collection").equals(start.get("collection")));
					require(row.get("revision").equals(start.get("revision")));
					for (var item : row.getAsJsonArray("layers")) {
						var step = item.getAsJsonObject();
						long position = step.get("position").getAsLong();
						switch (step.get("kind").getAsString()) {
							case "ZIP", "TAR" -> require(position > 0);
							case "GZIP", "XZ", "BZIP2" -> require(position == 0);
							default -> throw new IOException();
						}
					}
					row = data.next();
				} while (row != null && id.equals(row.get("input").getAsString()));
			}
			require(row == null && data.lines == receipt.payloads());
			var success = log.event(receipt, "success");
			require(log.next() == null && log.lines == receipt.reportEvents());
			for (String key : List.of("payloads", "inventoryBytes", "inventorySha256")) {
				require(success.get(key).toString().equals(receipt.json().get(key).toString()));
			}
		}
		var data = new Fingerprint(receipt.inventoryBytes(), receipt.inventorySha256());
		var log = new Fingerprint(receipt.reportBytes(), receipt.reportSha256());
		require(data.equals(Fingerprint.read(inventory)) && log.equals(Fingerprint.read(report)));
	}
}
