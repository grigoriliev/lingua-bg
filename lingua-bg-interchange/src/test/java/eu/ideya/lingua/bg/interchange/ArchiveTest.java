package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.ContainerOptions.DEFAULT;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;

import eu.ideya.lingua.bg.interchange.ContainerOptions.Mode;
import eu.ideya.lingua.bg.interchange.ResourceLocation.Step;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.commons.compress.archivers.tar.TarArchiveEntry;
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ArchiveTest {
	@TempDir Path dir;

	record Item(String name, byte[] data) {
		Item(String name) {
			this(name, new byte[0]);
		}
	}

	static byte[] tar(Item... items) throws IOException {
		return tar('0', items);
	}

	static byte[] tar(char type, Item... items) throws IOException {
		var bytes = new ByteArrayOutputStream();
		try(var out = new TarArchiveOutputStream(bytes, "UTF-8")) {
			out.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX);
			for(Item item : items) {
				byte flag = (byte) (item.name.endsWith("/") ? '5' : type);
				var entry = new TarArchiveEntry(item.name, flag, true);
				entry.setSize(item.data.length);
				out.putArchiveEntry(entry);
				out.write(item.data);
				out.closeArchiveEntry();
			}
		}
		return bytes.toByteArray();
	}

	ResourceSource file(byte[] data) throws IOException {
		return new ResourceSource(Files.write(dir.resolve("input"), data));
	}

	void reject(byte[] data) throws IOException {
		var source = file(data);
		assertThrows(IOException.class, () -> source.visit(DEFAULT, (w, in) -> fail()));
	}

	@Test
	void tarOrderAndLongNames() throws IOException {
		String name = "данни/".repeat(30) + "a";
		byte[] payload = {-1, 0, 7};
		var source = file(tar(new Item("dir/"), new Item(name), new Item(name, payload)));
		var steps = new ArrayList<Step>();
		source.visit(DEFAULT, (location, bytes) -> {
			var step = location.steps().getFirst();
			steps.add(step);
			assertEquals(name, step.name());
			assertArrayEquals(step.position() == 2 ? new byte[0] : payload, bytes.readAllBytes());
		});
		assertEquals(List.of(2L, 3L), steps.stream().map(Step::position).toList());
		file(tar()).visit(DEFAULT, (w, in) -> fail());
	}

	@Test
	void invalidTar() throws IOException {
		for(String name : List.of("../a", "a/../b", "/a", "a\\b", "D:a", "a\tb", "a\nb", "",
			"../" + "b".repeat(150))) {
			reject(tar(new Item(name)));
		}
		for(char type : "12346S".toCharArray()) reject(tar(type, new Item("a")));
		byte[] valid = tar(new Item("file", "abc".getBytes(UTF_8)));
		reject(Arrays.copyOf(valid, 514));
		var source = file(Arrays.copyOf(valid, valid.length - 1));
		assertThrows(IOException.class, () -> source.visit(DEFAULT, (w, in) -> {}));
	}

	static byte[] zip(Item... items) throws IOException {
		var bytes = new ByteArrayOutputStream();
		try(var out = new ZipOutputStream(bytes)) {
			for(Item item : items) {
				out.putNextEntry(new ZipEntry(item.name));
				out.write(item.data);
				out.closeEntry();
			}
		}
		return bytes.toByteArray();
	}

	static ByteBuffer little(byte[] data) {
		return ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
	}

	static int central(byte[] data) {
		return little(data).getInt(data.length - 6);
	}

	static byte[] link() throws IOException {
		byte[] data = zip(new Item("link", new byte[] {1}));
		little(data).putInt(central(data) + 38, 0120777 << 16);
		return data;
	}

	@Test
	void zipOrder() throws IOException {
		file(zip()).visit(DEFAULT, (w, in) -> fail());
		byte[] data = zip(new Item("d/"), new Item("ab"), new Item("cd", new byte[] {1}));
		int start = central(data);
		// Reverse two equal-length central records without moving their local headers.
		byte[] copy = data.clone();
		System.arraycopy(copy, start, data, start + 48, 48);
		System.arraycopy(copy, start + 48, data, start, 48);
		var names = new ArrayList<String>();
		file(data).visit(DEFAULT, (w, in) -> {
			var step = w.steps().getFirst();
			names.add(step.name());
			assertEquals(names.size() + 1, step.position());
			assertEquals(step.position() == 2 ? -1 : 1, in.read());
		});
		assertEquals(List.of("ab", "cd"), names);
	}

	@Test
	void zipMetadata() throws IOException {
		reject(link());
		reject(tar(new Item("nested", link())));
		for(String name : List.of("../a", "/a", "C:a", "a\\b", "a\tb", "")) {
			reject(zip(new Item(name)));
		}
		byte[] valid = zip(new Item("a", new byte[] {42}));
		int start = central(valid);
		for(int index : new int[] {6, 8, 14, 18, 22, 30, start + 16, start + 24, start + 46,
			valid.length - 6, valid.length - 10, valid.length - 12}) {
			byte[] data = valid.clone();
			data[index] ^= 2;
			reject(data);
		}
		for(int field : new int[] {6, 8}) {
			byte[] data = valid.clone();
			data[field] ^= 1;
			data[start + field + 2] ^= 1;
			reject(data);
		}
		reject(Arrays.copyOf(valid, valid.length - 1));
		valid[32] ^= 1;
		var source = file(valid);
		assertEquals("zip", source.inspect(DEFAULT));
		assertThrows(IOException.class, () -> source.visit(DEFAULT, (w, in) -> {}));
	}

	static byte[] nested() throws IOException {
		return zip(
			new Item("data/"),
			new Item("data/a.gz", CompressionTest.compress("gzip", new byte[] {1, 2, 3})),
			new Item("more.tar", tar(new Item("b", new byte[] {4})))
		);
	}

	private ContainerOptions select(String... names) {
		return new ContainerOptions(Mode.AUTO, 8, 100, 100000, List.of(names));
	}

	@Test
	void nestedTraversal() throws IOException {
		var source = file(nested());
		var views = new ArrayList<InputStream>();
		var chains = new ArrayList<String>();
		source.visit(DEFAULT, (w, in) -> {
			assertEquals(source.path(), w.root());
			chains.add(w.chain());
			assertEquals(views.isEmpty() ? 1 : 4, in.read());
			if(!views.isEmpty()) assertThrows(IOException.class, views.getFirst()::read);
			views.add(in);
		});
		assertEquals(List.of("zip+gzip", "zip+tar"), chains);
		source.visit(select("more.tar", "b"), (w, in) -> {
			assertEquals(List.of(new Step(Mode.ZIP, 3, "more.tar"), new Step(Mode.TAR, 1, "b")),
				w.steps());
			assertArrayEquals(new byte[] {4}, in.readAllBytes());
		});
		for(String name : List.of("b", "more.tar", "*", "data")) {
			assertThrows(IOException.class, () -> source.visit(select(name), (w, in) -> fail()));
		}
		var failure = new IOException();
		assertSame(failure, assertThrows(IOException.class, () -> source.visit(DEFAULT, (w, in) -> {
			assertEquals("zip+gzip", w.chain());
			throw failure;
		})));
		try(var children = Files.list(dir)) {
			assertEquals(List.of(source.path()), children.toList());
		}
	}

	@Test
	void duplicateSelection() throws IOException {
		var lower = new Item("данни/a", new byte[] {7, 8});
		byte[] data = tar(lower, new Item("данни/A"), lower);
		var source = file(CompressionTest.compress("gzip", data));
		assertEquals("gzip+tar", source.inspect(DEFAULT));
		var positions = new ArrayList<Long>();
		source.visit(select(lower.name), (w, in) -> {
			positions.add(w.steps().getLast().position());
			assertArrayEquals(lower.data, in.readAllBytes());
		});
		assertEquals(List.of(1L, 3L), positions);
	}

	private ContainerOptions limits(int depth, long entries, long bytes) {
		return new ContainerOptions(Mode.AUTO, depth, entries, bytes, List.of("a"));
	}

	@Test
	void sharedLimits() throws IOException {
		var a = new Item("a", new byte[] {1, 2, 3});
		var pair = file(zip(a, new Item("b", a.data)));
		pair.visit(limits(1, 2, 6), (w, in) -> {});
		pair.visit(new ContainerOptions(Mode.AUTO, 1, 2, 6, List.of()), (w, in) -> {});
		for(var options : List.of(limits(1, 2, 5), limits(1, 1, 6))) {
			assertThrows(IOException.class, () -> pair.visit(options, (w, in) -> in.read()));
		}
		byte[] gzip = CompressionTest.compress("gzip", a.data);
		var nested = file(zip(new Item("a", gzip)));
		nested.visit(limits(2, 1, gzip.length + 3), (w, in) -> {});
		for(var options : List.of(limits(1, 1, 1000), limits(2, 1, gzip.length + 2))) {
			assertThrows(IOException.class, () -> nested.visit(options, (w, in) -> {}));
		}
		byte[] tar = tar(a);
		var wrapped = file(CompressionTest.compress("gzip", tar));
		wrapped.visit(limits(2, 1, tar.length + 3), (w, in) -> {});
		var shortLimit = limits(2, 1, tar.length + 2);
		assertThrows(IOException.class, () -> wrapped.visit(shortLimit, (w, in) -> in.read()));
	}

	@Test
	void matchCannotHideLaterError() throws IOException {
		byte[] bad = CompressionTest.compress("gzip", new byte[100]);
		bad[bad.length - 8] ^= 1;
		for(Item second : List.of(new Item("bad", bad), new Item("../bad"))) {
			var source = file(zip(new Item("a"), second));
			var matches = new ArrayList<String>();
			assertThrows(IOException.class, () -> {
				source.visit(select("a"), (w, in) -> matches.add(w.steps().getFirst().name()));
			});
			assertEquals(List.of("a"), matches);
		}
	}
}
