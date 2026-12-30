package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Run separately with -Xmx32m. */
public class ProfileHeapCheck {
	private static ResourceProfile profile(int fields) throws IOException {
		var selections = IntStream.range(0, fields)
			.mapToObj(i -> "{\"target\":\"x" + i + "\",\"line\":true}")
			.collect(Collectors.joining(","));
		String json = """
			{"schemaVersion":1,"id":"heap","version":"1","resource":{"id":"demo"},
			"input":{"format":"text"},"fields":[%s]}""".formatted(selections);
		return ResourceProfile.load(new ByteArrayInputStream(json.getBytes(UTF_8)));
	}

	public static void main(String[] args) throws Exception {
		var path = Files.createTempFile("profile", ".txt");
		try {
			var digest = MessageDigest.getInstance("SHA-256");
			try(var writer = Files.newBufferedWriter(path)) {
				for(int i = 0; i < 40000; i++) {
					String row = i + "a".repeat(1024);
					writer.write(row + "\n");
					digest.update(("{\"x0\":\"" + row + "\"}\n").getBytes(UTF_8));
				}
			}
			var source = new ResourceSource(path);
			var sink = OutputStream.nullOutputStream();
			var events = OutputStream.nullOutputStream();
			var result = ResourceProfiles.run(profile(1), source, sink, events);
			var expected = HexFormat.of().formatHex(digest.digest());
			if(result.accepted() != 40000 || !expected.equals(result.outputSha256())) {
				throw new AssertionError();
			}
			System.out.println(result.accepted());
			Files.writeString(path, "a".repeat(65536));
			var report = new ByteArrayOutputStream();
			try {
				ResourceProfiles.run(profile(256), source, sink, report);
				throw new AssertionError();
			} catch(RecordFormatException e) {
				if(
					e.reason() != RecordFormatException.Reason.LIMIT ||
					!report.toString(UTF_8).contains("\"stage\":\"WRITE\"") ||
					!report.toString(UTF_8).contains("\"accepted\":0")
				) throw e;
				System.out.println(e.reason());
			}
		} finally {
			Files.delete(path);
		}
	}

}
