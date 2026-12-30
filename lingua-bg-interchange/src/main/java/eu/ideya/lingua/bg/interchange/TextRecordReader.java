package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;

import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;
import java.util.ArrayList;
import java.util.List;

/** Scanner state belongs to one payload. ASCII syntax never splits a valid UTF-8 sequence. */
final class TextRecordReader {
	private enum State { START, UNQUOTED, QUOTED, AFTER_QUOTE }

	private final RecordBudget budget;
	private final boolean csv;
	private final boolean stripInitialBom;
	private final int separator;
	private final RecordConsumer<List<String>> sink;
	private final CharsetDecoder decoder = UTF_8.newDecoder();
	private final ByteArrayOutputStream field = new ByteArrayOutputStream();
	private final List<String> fields = new ArrayList<>();
	private State state = State.START;
	private boolean afterCr;

	TextRecordReader(
		ResourceFormat<?> format, TextFormatOptions options, RecordConsumer<List<String>> sink
	) {
		budget = new RecordBudget(format, options);
		stripInitialBom = options.stripInitialBom();
		csv = format == TextFormats.CSV;
		separator = csv ? ',' : format == TextFormats.TSV ? '\t' : -1;
		this.sink = sink;
	}

	void read(InputStream input) throws IOException {
		if(stripInitialBom) readPrefix(input);
		for(int b; (b = input.read()) != -1;) accept(b);
		if(state == State.QUOTED) throw budget.failure(Reason.SYNTAX);
		if(state != State.START || !fields.isEmpty()) emit();
	}

	// Stop probing at the first mismatch so even a one-byte blank line can be delivered.
	private void readPrefix(InputStream input) throws IOException {
		byte[] marker = "\uFEFF".getBytes(UTF_8);
		for(int i = 0; i < marker.length; i++) {
			int b = input.read();
			if(b != Byte.toUnsignedInt(marker[i])) {
				for(int j = 0; j < i; j++) accept(Byte.toUnsignedInt(marker[j]));
				if(b != -1) accept(b);
				return;
			}
		}
	}

	private void accept(int b) throws IOException {
		if(afterCr) {
			afterCr = false;
			if(b == '\n') return;
		}
		if(state == State.QUOTED) {
			budget.addBytes(1);
			if(b == '"') state = State.AFTER_QUOTE;
			else field.write(b);
			return;
		}
		if(b == '\r' || b == '\n') {
			emit();
			afterCr = b == '\r';
			return;
		}
		budget.addBytes(1);
		if(csv && b == '"') {
			switch(state) {
				case START -> state = State.QUOTED;
				case AFTER_QUOTE -> {
					field.write('"');
					state = State.QUOTED;
				}
				default -> throw budget.failure(Reason.SYNTAX);
			}
		} else if(b == separator) {
			budget.nextField();
			finishField();
		} else {
			if(state == State.AFTER_QUOTE) throw budget.failure(Reason.SYNTAX);
			state = State.UNQUOTED;
			field.write(b);
		}
	}

	private void finishField() throws RecordFormatException {
		try {
			fields.add(decoder.decode(ByteBuffer.wrap(field.toByteArray())).toString());
		} catch(CharacterCodingException invalid) {
			throw budget.failure(Reason.ENCODING);
		}
		field.reset();
		state = State.START;
	}

	private void emit() throws IOException {
		finishField();
		sink.accept(fields);
		fields.clear();
		budget.nextRecord();
	}
}
