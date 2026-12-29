package eu.ideya.lingua.bg.interchange.internal;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.util.Arrays;
import org.apache.commons.compress.archivers.tar.TarUtils;

/** Read extensions iteratively so path overrides are checked before any normalization. */
final class TarReader {
	private static final byte[] END = new byte[512];
	private final InputStream input;
	private final Budget budget;
	private String path;
	private long size = -1;

	TarReader(InputStream input, Budget budget) {
		this.input = input;
		this.budget = budget;
	}

	void read(ArchiveMember member) throws IOException {
		long position = 0;
		boolean pending = false;
		while(true) {
			byte[] header = block();
			if(Arrays.equals(header, END)) {
				if(pending || !Arrays.equals(block(), END)) {
					throw new ContainerFailure("Invalid TAR end");
				}
				input.transferTo(OutputStream.nullOutputStream());
				return;
			}
			long length = length(header);
			byte type = header[156];
			if(type == 'L' || type == 'x' || type == 'X' || type == 'g') {
				extension(type, length);
				pending |= type != 'g';
			} else {
				budget.entry();
				position++;
				String name = path == null ? name(header) : path;
				ArchiveMember.validate(name);
				if(size >= 0) length = size;
				if(type == '5') {
					if(length != 0) throw new ContainerFailure("Nonempty TAR directory");
				} else if(type == 0 || type == '0') {
					member.visit(position, name, new MemberInput(input, length));
				} else {
					throw new ContainerFailure("Unsupported TAR entry type");
				}
				pending = false;
				path = null;
				size = -1;
			}
			input.skipNBytes((512 - length % 512) % 512);
		}
	}

	private byte[] block() throws IOException {
		byte[] data = input.readNBytes(512);
		if(data.length != 512) throw new EOFException("Truncated TAR");
		return data;
	}

	private static long length(byte[] header) throws IOException {
		try {
			if(!TarUtils.verifyCheckSum(header)) {
				throw new ContainerFailure("TAR checksum mismatch");
			}
			long length = TarUtils.parseOctalOrBinary(header, 124, 12);
			if(length < 0) throw new ContainerFailure("Invalid TAR size");
			return length;
		} catch(IllegalArgumentException e) {
			throw new ContainerFailure("Invalid TAR header", e);
		}
	}

	private static String name(byte[] header) throws IOException {
		String name = string(header, 0, 100);
		if("ustar".equals(string(header, 257, 6))) {
			String prefix = string(header, 345, 155);
			if(!prefix.isEmpty()) return prefix + "/" + name;
		}
		return name;
	}

	private static String string(byte[] bytes, int start, int length) throws IOException {
		int end = start;
		while(end < start + length && bytes[end] != 0) end++;
		return UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes, start, end - start)).toString();
	}

	private void extension(byte type, long length) throws IOException {
		if(length > 1 << 20) throw new ContainerFailure("TAR metadata limit exceeded");
		byte[] data = input.readNBytes((int) length);
		if(data.length != length) throw new EOFException("Truncated TAR extension");
		if(type == 'L') {
			path = string(data, 0, data.length);
			return;
		}
		// PAX lengths count bytes, including the decimal length, space and final LF.
		for(int start = 0; start < data.length;) {
			int space = start;
			while(space < data.length && data[space] != ' ') space++;
			int count = (int) decimal(string(data, start, space - start), data.length - start);
			int end = start + count;
			if(space + 2 >= end || data[end - 1] != '\n') throw new ContainerFailure("Invalid PAX");
			var record = ByteBuffer.wrap(data, space + 1, end - space - 2);
			String field = UTF_8.newDecoder().decode(record).toString();
			int equals = field.indexOf('=');
			if(equals < 1) throw new ContainerFailure("Invalid PAX field");
			String key = field.substring(0, equals);
			String value = field.substring(equals + 1);
			if(key.startsWith("GNU.sparse") || key.equals("SCHILY.realsize")) {
				throw new ContainerFailure("Sparse TAR entry");
			}
			if(type == 'g' && (key.equals("path") || key.equals("size"))) {
				throw new ContainerFailure("Invalid global PAX field");
			}
			if(key.equals("path")) path = value;
			if(key.equals("size")) size = decimal(value, Long.MAX_VALUE);
			start = end;
		}
	}

	private static long decimal(String value, long max) throws IOException {
		try {
			long number = Long.parseLong(value);
			if(number >= 0 && number <= max) return number;
		} catch(NumberFormatException ignored) {
			// Report malformed and out-of-range fields alike.
		}
		throw new ContainerFailure("Invalid PAX length");
	}
}
