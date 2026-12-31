package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;

import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.FilterReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PushbackReader;
import java.io.Reader;
import java.nio.charset.CharacterCodingException;
import java.util.Objects;

/**
 * Bound lexical constructs before the parser can buffer them. ASCII delimiters
 * never occur inside multibyte UTF-8. Leave grammar and matching to the parser.
 */
final class XmlInput extends InputStream {
	private enum State { TEXT, TAG, REFERENCE, COMMENT, CDATA, PI }

	private final InputStream source;
	private final byte[] buffer = new byte[8192];
	private int offset;
	private int end;
	private State state = State.TEXT;
	private int bytes;
	private int attributes;
	private int quote;
	private int previous;
	private int penultimate;
	private final StringBuilder prefix = new StringBuilder();
	long number = 1;
	IOException failure;

	XmlInput(InputStream source) {
		this.source = Objects.requireNonNull(source);
	}

	RecordFormatException error(Reason reason) {
		return new RecordFormatException("xml", number, reason);
	}

	Reader characters() throws IOException {
		var reader = new PushbackReader(new InputStreamReader(this, UTF_8.newDecoder()), 10);
		// Woodstox bootstraps with seven characters. For a short root such as <a/>
		// supply harmless prolog space so a path callback never has to wait for EOF.
		try {
			int first = reader.read();
			if(first == 0xFEFF) first = reader.read();
			if(first < 0 || first == 0xFEFF) throw error(Reason.SYNTAX);
			int next = reader.read();
			if(next >= 0) reader.unread(next);
			reader.unread(first);
			if(first != '<' || next != '?') reader.unread("       ".toCharArray());
		} catch(CharacterCodingException e) {
			throw error(Reason.ENCODING);
		}
		return new FilterReader(reader) {
			@Override
			public int read(char[] chars, int start, int count) throws IOException {
				try {
					int n = super.read(chars, start, count);
					for(int i = start; i < start + n; i++) {
						char c = chars[i];
						// The strict decoder has already validated surrogate pairs.
						if(!Character.isSurrogate(c) && !XmlEncoding.legal(c)) {
							throw error(Reason.SYNTAX);
						}
					}
					return n;
				} catch(CharacterCodingException e) {
					throw failure = error(Reason.ENCODING);
				} catch(IOException e) {
					throw failure = e;
				}
			}
		};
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
			end = source.read(buffer);
			offset = 0;
			if(end < 0) return -1;
		}
		int count = 0;
		while(count < length && offset < end) {
			int c = buffer[offset++] & 255;
			guard(c);
			b[start + count++] = (byte) c;
			// A later lexical failure must not mask a completed subtree.
			if(c == '>') break;
		}
		return count;
	}

	private void guard(int c) throws RecordFormatException {
		if(state == State.TEXT) {
			if(c != '<' && c != '&') return;
			state = c == '<' ? State.TAG : State.REFERENCE;
			bytes = attributes = quote = 0;
			prefix.setLength(0);
		}
		if(++bytes > XmlEncoding.MARKUP) throw error(Reason.LIMIT);
		switch(state) {
			case TAG -> {
				if(bytes <= 9) {
					prefix.append((char) c);
					if(bytes == 2 && c == '?') state = State.PI;
					if(bytes == 4 && prefix.toString().equals("<!--")) state = State.COMMENT;
					if(bytes == 9 && prefix.toString().equals("<![CDATA[")) state = State.CDATA;
					if(bytes == 9 && prefix.toString().equals("<!DOCTYPE")) {
						throw error(Reason.SYNTAX);
					}
				}
				if(quote != 0) {
					if(c == quote) quote = 0;
				} else if(c == '"' || c == '\'') {
					quote = c;
				} else if(c == '=') {
					if(++attributes > XmlEncoding.ATTRIBUTES) throw error(Reason.LIMIT);
				} else if(c == '>') state = State.TEXT;
			}
			case COMMENT -> {
				if(c == '>' && previous == '-' && penultimate == '-') state = State.TEXT;
			}
			case CDATA -> {
				if(c == '>' && previous == ']' && penultimate == ']') state = State.TEXT;
			}
			case PI -> { if(c == '>' && previous == '?') state = State.TEXT; }
			case REFERENCE -> { if(c == ';') state = State.TEXT; }
			default -> throw new AssertionError();
		}
		penultimate = previous;
		previous = c;
	}
}
