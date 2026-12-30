package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.ByteArrayInputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HexFormat;

/** Run from DEVELOPMENT.md with -Xmx32m. */
public class ConlluHeapCheck {
	public static void main(String[] args) throws Exception {
		var path = Files.createTempFile("sentences", ".conllu");
		try {
			var digest = MessageDigest.getInstance("SHA-256");
			try(var writer = Files.newBufferedWriter(path)) {
				for(int i = 0; i < 40000; i++) {
					String form = i + "a".repeat(1024);
					writer.write("# x\n1\t" + form + "\t_\t_\t_\t_\t_\t_\t_\t_\n\n");
					digest.update(("{\"form\":\"" + form + "\"}\n").getBytes(UTF_8));
				}
			}
			String json = """
				{"schemaVersion":1,"id":"heap","version":"1","resource":{"id":"demo"},
				"input":{"format":"conllu"},"fields":[{"target":"form","path":["rows",0,"FORM"]}]}
				""";
			var profile = ResourceProfile.load(new ByteArrayInputStream(json.getBytes(UTF_8)));
			var result = ResourceProfiles.run(
				profile,
				new ResourceSource(path),
				OutputStream.nullOutputStream(),
				OutputStream.nullOutputStream()
			);
			if(
				result.decoded() != 40000 ||
				result.completed() != 40000 ||
				result.accepted() != 40000 ||
				!result.outputSha256().equals(HexFormat.of().formatHex(digest.digest()))
			) throw new AssertionError();
			System.out.println(result.accepted());
		} finally {
			Files.delete(path);
		}
	}
}
