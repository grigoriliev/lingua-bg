package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.ContainerOptions.DEFAULT;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import eu.ideya.lingua.bg.interchange.ContainerOptions.Mode;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ResourceSourceTest {
	@TempDir Path dir;

	@Test
	void plainAndEmpty() throws IOException {
		for(byte[] data : new byte[][] {{}, {0, -1, 2}}) {
			var source = new ResourceSource(Files.write(dir.resolve("input"), data));
			assertEquals("plain", source.inspect(DEFAULT));
			var locations = new ArrayList<ResourceLocation>();
			source.visit(DEFAULT, (where, bytes) -> {
				locations.add(where);
				assertArrayEquals(data, bytes.readAllBytes());
			});
			assertEquals(1, locations.size());
			assertEquals(source.path(), locations.getFirst().root());
			assertEquals("plain", locations.getFirst().chain());
		}
	}

	@Test
	void invalidFiles() throws IOException {
		reject(dir);
		reject(dir.resolve("missing"));
		if(dir.getFileSystem().supportedFileAttributeViews().contains("posix")) {
			Path file = Files.createFile(dir.resolve("private"));
			Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("---------"));
			if(!Files.isReadable(file)) reject(file);
		}
	}

	private void reject(Path path) {
		var source = new ResourceSource(path);
		assertThrows(IOException.class, () -> source.inspect(DEFAULT));
		assertThrows(IOException.class, () -> source.visit(DEFAULT, (w, in) -> fail()));
	}

	@Test
	void positiveLimits() throws IOException {
		assertEquals(new ContainerOptions(Mode.AUTO, 8, 100000, 8589934592L, List.of()), DEFAULT);
		for(int n : new int[] {0, -1, Integer.MIN_VALUE}) {
			assertThrows(IllegalArgumentException.class, () -> limits(n, 1, 1));
			assertThrows(IllegalArgumentException.class, () -> limits(1, n, 1));
			assertThrows(IllegalArgumentException.class, () -> limits(1, 1, n));
		}
		assertThrows(IllegalArgumentException.class, () -> limits(65, 1, 1));
		var source = new ResourceSource(Files.write(dir.resolve("file"), new byte[900]));
		source.visit(limits(64, Long.MAX_VALUE, Long.MAX_VALUE), (w, in) -> in.skipNBytes(900));
		source.visit(limits(1, 1, 900), (w, in) -> assertEquals(900, in.readAllBytes().length));
		assertThrows(IOException.class, () -> source.visit(limits(1, 1, 899), (w, in) -> {}));
	}

	private ContainerOptions limits(int depth, long entries, long bytes) {
		return new ContainerOptions(Mode.AUTO, depth, entries, bytes, List.of());
	}

	@Test
	void readerBorrowsForOneCallback() throws IOException {
		byte[] data = {3, 5, -1};
		var source = new ResourceSource(Files.write(dir.resolve("input"), data));
		ResourceReader<byte[]> reader = (in, sink) -> sink.accept(in.readAllBytes());
		var views = new ArrayList<InputStream>();
		var failure = new IOException("sink");
		assertSame(failure, assertThrows(IOException.class, () -> source.visit(DEFAULT, (w, in) -> {
			views.add(in);
			reader.read(in, record -> { throw failure; });
		})));
		assertThrows(IOException.class, views.getFirst()::read);
		source.visit(DEFAULT, (w, in) -> {
			views.add(in);
			reader.read(in, record -> assertArrayEquals(data, record));
		});
		assertThrows(IOException.class, views.getLast()::read);
		source.visit(DEFAULT, (w, in) -> in.close());
		Files.delete(source.path());
	}

	@Test
	void signaturesIgnoreSuffixes() throws IOException {
		var source = new ResourceSource(dir.resolve("words.gz"));
		for(byte[] data : new byte[][] {{'P', 'K'}, {31}, new byte[1023], "words".getBytes()}) {
			Files.write(source.path(), data);
			assertEquals("plain", source.inspect(DEFAULT));
			for(Mode mode : Mode.values()) {
				if(mode == Mode.AUTO || mode == Mode.PLAIN) continue;
				assertThrows(IOException.class, () -> source.inspect(force(mode)));
			}
		}
		byte[] emptyTar = new byte[1024];
		Files.write(source.path(), emptyTar);
		assertEquals("tar", source.inspect(DEFAULT));
		source.visit(force(Mode.PLAIN), (w, in) -> assertArrayEquals(emptyTar, in.readAllBytes()));
		Files.write(source.path(), new byte[] {'P', 'K', 3, 4});
		assertEquals("zip", source.inspect(force(Mode.ZIP)));
	}

	private ContainerOptions force(Mode mode) {
		return new ContainerOptions(mode, 8, 100, 100000, List.of());
	}
}
