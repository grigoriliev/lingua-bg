package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.ContainerOptions.DEFAULT;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.interchange.ContainerOptions.Mode;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.zip.CRC32;
import java.util.zip.GZIPOutputStream;
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tukaani.xz.LZMA2Options;
import org.tukaani.xz.MemoryLimitException;
import org.tukaani.xz.XZOutputStream;

class CompressionTest {
	@TempDir Path dir;

	static byte[] compress(String mode, byte[] data) throws IOException {
		var buffer = new ByteArrayOutputStream();
		var settings = new LZMA2Options(1);
		try(OutputStream stream = switch(mode) {
			case "gzip" -> new GZIPOutputStream(buffer);
			case "bzip2" -> new BZip2CompressorOutputStream(buffer);
			default -> new XZOutputStream(buffer, settings);
		}) {
			stream.write(data);
		}
		return buffer.toByteArray();
	}

	private ResourceSource file(byte[] data) throws IOException {
		return new ResourceSource(Files.write(dir.resolve("words"), data));
	}

	@ParameterizedTest
	@ValueSource(strings = {"gzip", "bzip2", "xz"})
	void decode(String mode) throws IOException {
		byte[] payload = new byte[2000];
		new Random(3).nextBytes(payload);
		byte[] encoded = compress(mode, payload);
		var source = file(encoded);
		assertEquals(mode, source.inspect(DEFAULT));
		source.visit(limit(2000), (w, in) -> assertArrayEquals(payload, in.readAllBytes()));
		assertThrows(IOException.class, () -> source.visit(limit(1999), (w, in) -> {}));
		var plain = new ContainerOptions(Mode.PLAIN, 1, 1, 10000, List.of());
		source.visit(plain, (w, in) -> assertArrayEquals(encoded, in.readAllBytes()));
		var pair = new ByteArrayOutputStream();
		pair.write(encoded);
		pair.write(encoded);
		file(pair.toByteArray()).visit(limit(4000), (w, in) -> {
			assertArrayEquals(payload, in.readNBytes(2000));
			assertArrayEquals(payload, in.readAllBytes());
		});
		reject(Arrays.copyOf(encoded, encoded.length - 4));
		encoded[encoded.length - 6] ^= 16;
		reject(encoded);
	}

	private void reject(byte[] data) throws IOException {
		var source = file(data);
		assertThrows(IOException.class, () -> source.visit(DEFAULT, (w, in) -> {}));
	}

	private ContainerOptions limit(int bytes) {
		return new ContainerOptions(Mode.AUTO, 2, 1, bytes, List.of());
	}

	@Test
	void decoderMemoryLimits() throws IOException {
		// Request a 64 MiB dictionary without allocating it in the test encoder.
		byte[] encoded = compress("xz", new byte[2000]);
		encoded[16] = 28;
		var crc = new CRC32();
		crc.update(encoded, 12, 8);
		ByteBuffer.wrap(encoded).order(ByteOrder.LITTLE_ENDIAN).putInt(20, (int) crc.getValue());
		var xz = file(encoded);
		assertThrows(MemoryLimitException.class, () -> xz.inspect(DEFAULT));
		byte[] header = new byte[1100000];
		Arrays.fill(header, 10, header.length, (byte) 'a');
		header[0] = 31;
		header[1] = -117;
		header[2] = 8;
		header[3] = 8;
		reject(header);
	}

	@Test
	void nestedOutputsShareBudget() throws IOException {
		byte[] gzip = compress("gzip", new byte[50]);
		var source = file(compress("xz", gzip));
		assertEquals("xz+gzip", source.inspect(DEFAULT));
		source.visit(limit(gzip.length + 50), (w, in) -> {});
		assertThrows(IOException.class, () -> source.visit(limit(gzip.length + 49), (w, in) -> {}));
	}

	@Test
	void drainChecksTrailerButFailureStopsImmediately() throws IOException {
		byte[] payload = new byte[20000];
		new Random(5).nextBytes(payload);
		byte[] gzip = compress("gzip", payload);
		var source = file(gzip);
		var partial = new java.util.ArrayList<Integer>();
		ResourceVisitor visitor = (w, in) -> partial.add(in.read());
		assertThrows(IOException.class, () -> source.visit(limit(19999), visitor));
		gzip[gzip.length - 8] ^= 1;
		file(gzip);
		assertThrows(IOException.class, () -> source.visit(DEFAULT, visitor));
		assertEquals(List.of(payload[0] & 255, payload[0] & 255), partial);
		var failure = new IOException("client");
		assertSame(failure, assertThrows(IOException.class, () -> source.visit(DEFAULT, (w, in) -> {
			in.read();
			throw failure;
		})));
	}
}
