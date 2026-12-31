package eu.ideya.lingua.bg.interchange;

import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.IOException;
import java.io.InputStream;

/**
 * Bound lines before Rio's line reader and Turtle tokens before lexical buffering.
 * UTF-8 continuation bytes cannot be mistaken for ASCII punctuation. Yield at
 * newlines so a malformed later line cannot hide an earlier complete statement.
 */
final class RdfInput extends InputStream {
	private final InputStream source;
	private final RdfReader reader;
	private final boolean turtle;
	private final int limit;
	private final byte[] bytes = new byte[8192];
	private int offset, end;
	private int size, depth, delimiter, quotes;
	private boolean opening, longString, escaped;
	private int digits, scalar;

	RdfInput(InputStream source, RdfReader reader, boolean turtle, int limit) {
		this.source = source;
		this.reader = reader;
		this.turtle = turtle;
		this.limit = limit;
	}

	@Override
	public int read() throws IOException {
		byte[] one = new byte[1];
		return read(one, 0, 1) < 0 ? -1 : one[0] & 255;
	}

	@Override
	public int read(byte[] b, int start, int length) throws IOException {
		if(length == 0) return 0;
		if(end < 0) return -1;
		if(offset == end) {
			try {
				end = source.read(bytes);
			} catch(IOException | RuntimeException ex) {
				throw new RdfReader.Abort(ex);
			}
			offset = 0;
			if(end < 0) return -1;
		}
		int count = 0;
		while(count < length && offset < end) {
			int c = bytes[offset] & 255;
			guard(c);
			b[start + count++] = bytes[offset++];
			if(c == '\n' || c == '\r' || turtle && c == '.') break;
		}
		return count;
	}

	private void guard(int c) throws RecordFormatException {
		boolean newline = c == '\r' || c == '\n';
		if(!turtle) {
			if(newline) size = 0;
			else increment();
		}
		if(delimiter == '#') {
			if(newline) endToken();
			else if(turtle) increment();
			return;
		}
		if(digits != 0) {
			if(turtle) increment();
			int digit = Character.digit(c, 16);
			if(digit < 0) throw reader.error(Reason.SYNTAX);
			scalar = scalar * 16 + digit;
			if(--digits == 0 && (!Character.isValidCodePoint(scalar) ||
				scalar >= 0xd800 && scalar <= 0xdfff)) {
				throw reader.error(Reason.SYNTAX);
			}
			return;
		}
		if(escaped) {
			if(turtle) increment();
			escaped = false;
			digits = c == 'u' ? 4 : c == 'U' ? 8 : 0;
			scalar = 0;
			return;
		}
		if(opening) {
			if(delimiter == c) {
				if(turtle) increment();
				if(++quotes == 3) {
					longString = true;
					opening = false;
					quotes = 0;
				}
				return;
			}
			opening = false;
			if(quotes == 2) endToken();
			quotes = 0;
		}
		if(c == '\\') {
			if(turtle) increment();
			escaped = true;
			quotes = 0;
		} else if(delimiter != 0) {
			if(turtle) increment();
			if(delimiter == '>' && c == '<') throw reader.error(Reason.SYNTAX);
			if(c != delimiter) quotes = 0;
			else if(!longString || ++quotes == 3) endToken();
		} else {
			switch(c) {
				case '<', '#', '"', '\'' -> {
					delimiter = c == '<' ? '>' : c;
					opening = c == '"' || c == '\'';
					quotes = opening ? 1 : 0;
					if(turtle) size = 1;
				}
				case '(', '[' -> {
					if(++depth > 64) throw reader.error(Reason.LIMIT);
					if(turtle) size = 0;
				}
				case ')', ']' -> {
					depth--;
					if(turtle) size = 0;
				}
				case '{', '}', '~', '|' -> throw reader.error(Reason.SYNTAX);
				case ' ', '\t', '\r', '\n', ';', ',' -> {
					if(turtle) size = 0;
				}
				default -> {
					if(turtle) increment();
				}
			}
		}
	}

	private void endToken() {
		if(turtle) size = 0;
		quotes = delimiter = 0;
		longString = false;
	}

	private void increment() throws RecordFormatException {
		if(size == limit) throw reader.error(Reason.LIMIT);
		size++;
	}
}
