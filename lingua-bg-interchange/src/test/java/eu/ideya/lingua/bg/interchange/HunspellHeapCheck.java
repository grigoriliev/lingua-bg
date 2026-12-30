package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.ByteArrayInputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HexFormat;

/** Run on JDK 21 with -Xmx32m as described in DEVELOPMENT.md. */
public class HunspellHeapCheck {
	public static void main(String[] args) throws Exception {
		check("dic", "9223372036854775807\n", "", "word");
		check("aff", "# comment\n", "X ", "arguments");
	}

	private static void check(
		String role, String header, String prefix, String key
	) throws Exception {
		var path = Files.createTempFile("hunspell", role);
		try {
			var digest = MessageDigest.getInstance("SHA-256");
			try(var writer = Files.newBufferedWriter(path)) {
				writer.write(header);
				for(int i = 0; i < 40000; i++) {
					String value = i + "a".repeat(1024);
					writer.write(prefix + value + "\n");
					digest.update(("{\"v\":\"" + value + "\"}\n").getBytes(UTF_8));
				}
			}
			String json = """
				{"schemaVersion":1,"id":"heap","version":"1","resource":{"id":"demo"},
				"input":{"format":"hunspell-%s"},"fields":[{"target":"v","path":["%s"]}]}
				""".formatted(role, key);
			var profile = ResourceProfile.load(new ByteArrayInputStream(json.getBytes(UTF_8)));
			var result = ResourceProfiles.run(
				profile,
				new ResourceSource(path),
				OutputStream.nullOutputStream(),
				OutputStream.nullOutputStream()
			);
			if(
				result.decoded() != 40001 ||
				result.completed() != 40001 ||
				result.filtered() != 1 ||
				result.accepted() != 40000 ||
				!result.outputSha256().equals(HexFormat.of().formatHex(digest.digest()))
			) throw new AssertionError();
			System.out.println(role + " " + result.accepted());
		} finally {
			Files.delete(path);
		}
	}
}
