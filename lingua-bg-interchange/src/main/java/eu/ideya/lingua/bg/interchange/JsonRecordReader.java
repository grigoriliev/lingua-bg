package eu.ideya.lingua.bg.interchange;

import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Scan ASCII boundaries one byte at a time without reading past a completed record. */
final class JsonRecordReader {
	private final JsonFraming framing;
	private final JsonFormatOptions options;
	private final RecordConsumer<? super JsonValue> sink;
	private final ByteArrayOutputStream frame = new ByteArrayOutputStream();
	private long number = 1;

	JsonRecordReader(
		JsonFraming framing, JsonFormatOptions options, RecordConsumer<? super JsonValue> sink
	) {
		this.framing = framing;
		this.options = options;
		this.sink = sink;
	}

	void read(InputStream input) throws IOException {
		switch(framing) {
			case DOCUMENT -> {
				for(int b; (b = input.read()) != -1;) append(b);
				emit();
			}
			case LINES -> lines(input);
			case ARRAY -> array(input);
		}
	}

	private void lines(InputStream input) throws IOException {
		for(int b; (b = input.read()) != -1;) {
			if(b == '\r') {
				if(input.read() != '\n') throw failure(Reason.SYNTAX);
				emit();
			} else if(b == '\n') {
				emit();
			} else {
				append(b);
			}
		}
		if(frame.size() > 0) emit();
	}

	private void array(InputStream input) throws IOException {
		int start = nextNonSpace(input);
		if(start >= 128) throw failure(Reason.ENCODING);
		if(start != '[') throw failure(Reason.SYNTAX);

		// In an empty array even a long run of whitespace belongs to the framing.
		int b = input.read();
		while(space(b)) {
			if(frame.size() < options.maxRecordBytes()) frame.write(b);
			b = input.read();
		}
		if(b != ']') elements(input, b);
		int trailing = nextNonSpace(input);
		if(trailing >= 128) throw failure(Reason.ENCODING);
		if(trailing != -1) throw failure(Reason.SYNTAX);
	}

	private void elements(InputStream input, int first) throws IOException {
		int depth = 0;
		boolean quoted = false;
		boolean escaped = false;
		for(int b = first; b != -1; b = input.read()) {
			if(quoted) {
				if(escaped) escaped = false;
				else if(b == '\\') escaped = true;
				else if(b == '"') quoted = false;
			} else if(b == '"') {
				quoted = true;
			} else if(b == '[' || b == '{') {
				if(++depth > options.maxDepth()) throw failure(Reason.LIMIT);
			} else if(depth == 0 && (b == ',' || b == ']')) {
				emit();
				if(b == ']') return;
				continue;
			} else if(b == ']' || b == '}') {
				if(--depth < 0) throw failure(Reason.SYNTAX);
			}
			append(b);
		}
		throw failure(Reason.SYNTAX);
	}

	private static boolean space(int b) {
		return b == ' ' || b == '\t' || b == '\r' || b == '\n';
	}

	private static int nextNonSpace(InputStream input) throws IOException {
		int b;
		do {
			b = input.read();
		} while(space(b));
		return b;
	}

	private void append(int b) throws RecordFormatException {
		if(frame.size() == options.maxRecordBytes()) throw failure(Reason.LIMIT);
		frame.write(b);
	}

	private void emit() throws IOException {
		var codec = new JsonCodec(framing.id, number, options);
		sink.accept(codec.decode(frame.toByteArray()));
		frame.reset();
		number++;
	}

	private RecordFormatException failure(Reason reason) {
		return new RecordFormatException(framing.id, number, reason);
	}
}
