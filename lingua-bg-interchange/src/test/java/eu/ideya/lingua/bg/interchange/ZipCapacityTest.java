package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.ContainerOptions.DEFAULT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ZipCapacityTest {
	@TempDir Path dir;

	// One STORED entry with a one-byte name has 100 bytes of ZIP framing.
	private Path stored(int length) throws IOException {
		Path path = dir.resolve("stored");
		var crc = new CRC32();
		int size = length - 100;
		byte[] block = new byte[8192];
		block[0] = 1;
		for(int i = 0; i < size; i += block.length) {
			crc.update(block, 0, Math.min(block.length, size - i));
		}
		try(var zip = new ZipOutputStream(Files.newOutputStream(path))) {
			var entry = new ZipEntry("a");
			entry.setMethod(ZipEntry.STORED);
			entry.setSize(size);
			entry.setCrc(crc.getValue());
			zip.putNextEntry(entry);
			for(int i = 0; i < size; i += block.length) {
				zip.write(block, 0, Math.min(block.length, size - i));
			}
		}
		assertEquals(length, Files.size(path));
		return path;
	}

	private ResourceSource wrap(Path file, int copies) throws IOException {
		Path path = dir.resolve("archive");
		try(var tar = new TarArchiveOutputStream(Files.newOutputStream(path))) {
			for(int i = 0; i < copies; i++) {
				var entry = new TarArchiveEntry("zip");
				entry.setSize(Files.size(file));
				tar.putArchiveEntry(entry);
				Files.copy(file, tar);
				tar.closeArchiveEntry();
			}
		}
		return new ResourceSource(path);
	}

	@Test
	void capacity() throws IOException {
		var chains = new ArrayList<String>();
		ResourceVisitor visitor = (w, in) -> chains.add(w.chain());
		Path large = stored((64 << 20) + 1);
		new ResourceSource(large).visit(DEFAULT, visitor);
		var excess = wrap(large, 1);
		assertLimit(excess);
		wrap(stored(64 << 20), 1).visit(DEFAULT, visitor);
		wrap(stored(40 << 20), 2).visit(DEFAULT, visitor);
		assertEquals("[zip, tar+zip, tar+zip, tar+zip]", chains.toString());
	}

	@Test
	void activeAncestorsCount() throws IOException {
		Path inner = stored(64 << 20);
		Path outer = dir.resolve("outer");
		try(var zip = new ZipOutputStream(Files.newOutputStream(outer))) {
			zip.putNextEntry(new ZipEntry("inner"));
			Files.copy(inner, zip);
		}
		assertLimit(wrap(outer, 1));
	}

	private void assertLimit(ResourceSource source) {
		var failure = assertThrows(IOException.class, () -> {
			source.visit(DEFAULT, (w, in) -> fail());
		});
		assertEquals("Embedded ZIP buffer limit exceeded", failure.getMessage());
	}
}
