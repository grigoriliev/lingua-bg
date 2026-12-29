package eu.ideya.lingua.bg.interchange.internal;

import static java.nio.ByteOrder.LITTLE_ENDIAN;

import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.SeekableByteChannel;
import java.util.SortedMap;
import java.util.TreeMap;

/** Index only offsets. Read each member's metadata on demand in local header order. */
final class ZipDirectory {
	static final long SENTINEL = 0xffffffffL;
	private final SeekableByteChannel channel;
	private final long start;
	private final int count;
	private final long directoryEnd;

	ZipDirectory(SeekableByteChannel channel, Budget budget) throws IOException {
		this.channel = channel;
		long size = channel.size();
		int length = (int) Math.min(size, 65535 + 22);
		var tail = read(size - length, length);
		int i = length - 22;
		while(i >= 0 && (tail.getInt(i) != 0x06054b50 || u16(tail, i + 20) != length - i - 22)) {
			i--;
		}
		check(i >= 0 && tail.getInt(i + 4) == 0 && u16(tail, i + 8) == u16(tail, i + 10));
		long end = size - length + i;
		long entries = u16(tail, i + 10);
		long bytes = u32(tail, i + 12);
		long offset = u32(tail, i + 16);
		if(end >= 20 && read(end - 20, 4).getInt() == 0x07064b50) {
			var locator = read(end - 20, 20);
			check(locator.getInt(4) == 0 && locator.getInt(16) == 1);
			long location = locator.getLong(8);
			var zip64 = read(location, 56);
			check(zip64.getInt() == 0x06064b50 && zip64.getLong(4) == end - location - 32);
			check(zip64.getLong(16) == 0 && zip64.getLong(24) == zip64.getLong(32));
			check(entries == 65535 || entries == zip64.getLong(32));
			check(bytes == SENTINEL || bytes == zip64.getLong(40));
			check(offset == SENTINEL || offset == zip64.getLong(48));
			entries = zip64.getLong(32);
			bytes = zip64.getLong(40);
			offset = zip64.getLong(48);
			end = location;
		}
		check(offset >= 0 && bytes >= 0 && end - offset == bytes);
		check(entries >= 0 && entries <= bytes / 46);
		if(entries > 1_000_000 || bytes > 64L << 20) {
			throw new ContainerFailure("ZIP directory limit exceeded");
		}
		budget.checkEntries(entries);
		start = offset;
		directoryEnd = end;
		count = (int) entries;
	}

	long start() {
		return start;
	}

	SortedMap<Long, Long> index() throws IOException {
		var offsets = new TreeMap<Long, Long>();
		long cursor = start;
		for(int n = 0; n < count; n++) {
			check(directoryEnd - cursor >= 46);
			var header = read(cursor, 46);
			check(header.getInt() == 0x02014b50 && u16(header, 34) == 0);
			long local = u32(header, 42);
			int name = u16(header, 28);
			int extra = u16(header, 30);
			check(46 + name + extra + u16(header, 32) <= directoryEnd - cursor);
			if(local == SENTINEL) {
				var sizes = zip64(read(cursor + 46 + name, extra));
				if(u32(header, 24) == SENTINEL) nextSize(sizes);
				if(u32(header, 20) == SENTINEL) nextSize(sizes);
				local = nextSize(sizes);
			}
			check(local < start && offsets.put(local, cursor) == null);
			cursor += 46 + name + extra + u16(header, 32);
		}
		check(offsets.isEmpty() ? start == 0 : offsets.firstKey() == 0);
		check(cursor == directoryEnd);
		return offsets;
	}

	static ByteBuffer zip64(ByteBuffer extra) throws IOException {
		while(extra.remaining() >= 4) {
			int type = extra.getShort() & 65535;
			int n = extra.getShort() & 65535;
			check(n <= extra.remaining());
			if(type == 1) return extra.slice(extra.position(), n).order(LITTLE_ENDIAN);
			extra.position(extra.position() + n);
		}
		throw new ContainerFailure("Missing ZIP64 information");
	}

	static long nextSize(ByteBuffer extra) throws IOException {
		check(extra.remaining() >= 8);
		long value = extra.getLong();
		check(value >= 0);
		return value;
	}

	ByteBuffer read(long offset, int length) throws IOException {
		check(offset >= 0);
		channel.position(offset);
		var data = ByteBuffer.allocate(length).order(LITTLE_ENDIAN);
		while(data.hasRemaining()) {
			if(channel.read(data) < 0) throw new EOFException("Truncated ZIP");
		}
		return data.flip();
	}

	static void check(boolean valid) throws IOException {
		if(!valid) throw new ContainerFailure("Inconsistent ZIP metadata");
	}

	static int u16(ByteBuffer data, int index) {
		return Short.toUnsignedInt(data.getShort(index));
	}

	static long u32(ByteBuffer data, int index) {
		return Integer.toUnsignedLong(data.getInt(index));
	}
}
