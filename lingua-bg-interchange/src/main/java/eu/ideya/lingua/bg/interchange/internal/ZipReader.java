package eu.ideya.lingua.bg.interchange.internal;

import static eu.ideya.lingua.bg.interchange.internal.ZipDirectory.SENTINEL;
import static eu.ideya.lingua.bg.interchange.internal.ZipDirectory.check;
import static eu.ideya.lingua.bg.interchange.internal.ZipDirectory.nextSize;
import static eu.ideya.lingua.bg.interchange.internal.ZipDirectory.u16;
import static eu.ideya.lingua.bg.interchange.internal.ZipDirectory.u32;
import static eu.ideya.lingua.bg.interchange.internal.ZipDirectory.zip64;
import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.SeekableByteChannel;
import java.util.Arrays;
import java.util.zip.CRC32;
import java.util.zip.CheckedInputStream;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;

final class ZipReader {
	private final SeekableByteChannel channel;
	private final Budget budget;
	private final ZipDirectory directory;

	ZipReader(SeekableByteChannel channel, Budget budget) throws IOException {
		this.channel = channel;
		this.budget = budget;
		directory = new ZipDirectory(channel, budget);
	}

	void read(ArchiveMember member) throws IOException {
		var index = directory.index();
		long position = 0;
		var entries = index.entrySet().iterator();
		if(!entries.hasNext()) return;
		var entry = entries.next();
		while(entry != null) {
			budget.entry();
			var next = entries.hasNext() ? entries.next() : null;
			long end = next == null ? directory.start() : next.getKey();
			visit(entry.getKey(), entry.getValue(), end, ++position, member);
			entry = next;
		}
	}

	private void visit(
		long offset, long central, long boundary, long position, ArchiveMember member
	) throws IOException {
		var header = directory.read(central, 46);
		int flags = u16(header, 8);
		int method = u16(header, 10);
		if((flags & ~0x080e) != 0) throw new ContainerFailure("Encrypted or unsupported ZIP flags");
		if(method != 0 && method != 8) throw new ContainerFailure("Unsupported ZIP method");

		int length = u16(header, 28);
		var raw = directory.read(central + 46, length);
		String name = UTF_8.newDecoder().decode(raw).toString();
		ArchiveMember.validate(name);
		long attrs = u32(header, 38);
		int type = (int) (attrs >>> 16) & 0170000;
		boolean folder = name.endsWith("/");
		if(type != 0 && type != (folder ? 0040000 : 0100000)) {
			throw new ContainerFailure("Unsupported ZIP entry type");
		}
		check((attrs & 8) == 0 && ((attrs & 16) == 0 || folder));
		var fields = directory.read(central + 46 + length, u16(header, 30));
		var sizes = sizes(header, 20, fields, raw.array());
		long crc = u32(header, 16);
		check(!folder || sizes.plain == 0);
		check(method != 0 || sizes.plain == sizes.packed);

		var local = directory.read(offset, 30);
		check(local.getInt() == 0x04034b50 && u16(local, 6) == flags && u16(local, 8) == method);
		check(u16(local, 26) == length);
		check(Arrays.equals(raw.array(), directory.read(offset + 30, length).array()));
		int extra = u16(local, 28);
		long data = offset + 30 + length + extra;
		boolean descriptor = (flags & 8) != 0;
		check(data <= boundary);
		var localSizes = sizes(local, 18, directory.read(data - extra, extra), raw.array());
		check(localSizes.plain == sizes.plain || descriptor && localSizes.plain == 0);
		check(localSizes.packed == sizes.packed || descriptor && localSizes.packed == 0);
		check(u32(local, 14) == crc || descriptor && u32(local, 14) == 0);
		check(sizes.packed <= boundary - data);
		long end = data + sizes.packed;
		if(descriptor) end = descriptor(end, crc, sizes, localSizes.wide || sizes.wide);
		check(end == boundary);

		channel.position(data);
		var content = new MemberInput(Channels.newInputStream(channel), sizes.packed);
		Inflater inflater = method == 8 ? new Inflater(true) : null;
		try(InputStream bytes = inflater == null ? content : new InflaterInputStream(
			content, inflater, 8192
		)) {
			var checked = new CheckedInputStream(bytes, new CRC32());
			var payload = new MemberInput(checked, sizes.plain);
			if(!folder) member.visit(position, name, payload);
			if(checked.read() != -1 || checked.getChecksum().getValue() != crc) {
				throw new ContainerFailure("ZIP size or CRC mismatch");
			}
			if(inflater != null) {
				check(inflater.finished() && inflater.getBytesRead() == sizes.packed);
			}
		} finally {
			if(inflater != null) inflater.end();
		}
	}

	private record Sizes(long packed, long plain, boolean wide) {}

	private Sizes sizes(
		ByteBuffer header, int index, ByteBuffer extra, byte[] name
	) throws IOException {
		validateExtra(extra.duplicate().order(extra.order()), name);
		long packed = u32(header, index);
		long plain = u32(header, index + 4);
		boolean wide = packed == SENTINEL || plain == SENTINEL;
		if(wide) {
			var data = zip64(extra);
			if(plain == SENTINEL) plain = nextSize(data);
			if(packed == SENTINEL) packed = nextSize(data);
		}
		return new Sizes(packed, plain, wide);
	}

	// Reject alternate path or type declarations that could change the inventory.
	private static void validateExtra(ByteBuffer fields, byte[] name) throws IOException {
		while(fields.hasRemaining()) {
			check(fields.remaining() >= 4);
			int id = Short.toUnsignedInt(fields.getShort());
			int size = Short.toUnsignedInt(fields.getShort());
			check(size <= fields.remaining());
			int start = fields.position();
			if(id == 0x7075) { // Info-ZIP Unicode path
				check(size == name.length + 5 && fields.get(start) == 1);
				var crc = new CRC32();
				crc.update(name);
				check(u32(fields, start + 1) == crc.getValue());
				check(fields.slice(start + 5, size - 5).equals(ByteBuffer.wrap(name)));
			} else if(id == 0x756e) { // ASi Unix mode and optional link target
				check(size == 14);
				int type = u16(fields, start + 4) & 0170000;
				check(type == (name[name.length - 1] == '/' ? 0040000 : 0100000));
			}
			fields.position(start + size);
		}
	}

	private long descriptor(long offset, long crc, Sizes sizes, boolean wide) throws IOException {
		if(directory.read(offset, 4).getInt() == 0x08074b50) offset += 4;
		var data = directory.read(offset, wide ? 20 : 12);
		check(u32(data, 0) == crc);
		check((wide ? data.getLong(4) : u32(data, 4)) == sizes.packed);
		check((wide ? data.getLong(12) : u32(data, 8)) == sizes.plain);
		return offset + data.limit();
	}
}
