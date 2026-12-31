package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.ByteArrayInputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.concurrent.Executors;

/** Two concurrent runs of one profile over the same file with a shared 32 MiB heap. */
public class XmlHeapCheck {
	public static void main(String[] args) throws Exception {
		var path = Files.createTempFile("entries", ".xml");
		try {
			var digest = MessageDigest.getInstance("SHA-256");
			try(var writer = Files.newBufferedWriter(path)) {
				writer.write("<lex>");
				for(int i = 0; i < 500000; i++) {
					writer.write("<skip" + i + "/>");
					if(i % 10 == 0) {
						String form = i + "а".repeat(400);
						writer.write("<e>" + form + "</e>");
						digest.update(("{\"v\":[\"" + form + "\"]}\n").getBytes(UTF_8));
					}
				}
				writer.write("</lex>");
			}
			String json = """
				{"schemaVersion":1,"id":"heap","version":"1","resource":{"id":"demo"},
				"input":{"format":"xml","recordPath":["lex","e"]},
				"fields":[{"target":"v","texts":[]}]}
				""";
			var profile = ResourceProfile.load(new ByteArrayInputStream(json.getBytes(UTF_8)));
			var source = new ResourceSource(path);
			var expected = HexFormat.of().formatHex(digest.digest());
			try(var pool = Executors.newFixedThreadPool(2)) {
				var other = pool.submit(() -> check(profile, source, expected));
				System.out.println(check(profile, source, expected));
				System.out.println(other.get());
			}
		} finally {
			Files.delete(path);
		}
	}

	private static long check(
		ResourceProfile profile, ResourceSource source, String expected
	) throws Exception {
		var run = ResourceProfiles.run(
			profile, source, OutputStream.nullOutputStream(), OutputStream.nullOutputStream()
		);
		if(
			run.inputBytes() <= 32 << 20 ||
			run.decoded() != 50000 ||
			run.completed() != 50000 ||
			run.accepted() != 50000 ||
			!expected.equals(run.outputSha256())
		) throw new AssertionError();
		return run.accepted();
	}
}
