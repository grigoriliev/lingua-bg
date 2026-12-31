package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.InputStream;
import java.io.OutputStream;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;

/** Standalone streaming check under a small heap, see DEVELOPMENT.md. */
public final class RdfHeapCheck {
	private static final int COUNT = 500_000;

	private RdfHeapCheck() {}

	public static void main(String[] args) throws Exception {
		var registry = RdfFormats.registry();
		for(var format : List.of(RdfFormats.TTL, RdfFormats.NT, RdfFormats.NQ)) {
			var expected = MessageDigest.getInstance("SHA-256");
			var actual = MessageDigest.getInstance("SHA-256");
			var input = new Lines(expected);
			var output = new DigestOutputStream(OutputStream.nullOutputStream(), actual);
			long[] count = {0};
			try(var session = registry.streamingWriter(format).orElseThrow().open(output)) {
				registry.reader(format).orElseThrow().read(input, statement -> {
					session.accept(statement);
					count[0]++;
				});
				session.finish();
			}
			byte[] digest = actual.digest();
			if(count[0] != COUNT || !MessageDigest.isEqual(expected.digest(), digest)) {
				throw new AssertionError(format.id());
			}
			System.out.printf("%s %d %d %s%n", format.id(), count[0], input.bytes,
				HexFormat.of().formatHex(digest));
		}
	}

	private static final class Lines extends InputStream {
		private final MessageDigest expected;
		private byte[] line = new byte[0];
		private int offset, index;
		private long bytes;

		Lines(MessageDigest expected) {
			this.expected = expected;
		}

		@Override
		public int read() {
			if(offset == line.length) {
				if(index == COUNT) return -1;
				String tail = "x" + index + " <https://example.org/p" + index
					+ "> \"001\"^^<https://example.org/d" + index + "> .\n";
				expected.update(("_:b1_l" + tail).getBytes(UTF_8));
				line = ("_:" + tail).getBytes(UTF_8);
				bytes += line.length;
				offset = 0;
				index++;
			}
			return line[offset++] & 255;
		}
	}
}
