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

final class ConlluReader {
	private final RecordBudget budget;
	private final boolean stripInitialBom;
	private final RecordConsumer<? super ConlluSentence> sink;
	private final CharsetDecoder decoder = UTF_8.newDecoder();
	private final ByteArrayOutputStream line = new ByteArrayOutputStream();
	private final List<String> comments = new ArrayList<>();
	private final List<ConlluRow> rows = new ArrayList<>();
	private int terminator;

	ConlluReader(TextFormatOptions options, RecordConsumer<? super ConlluSentence> sink) {
		budget = new RecordBudget(ConlluFormats.CONLLU, options);
		stripInitialBom = options.stripInitialBom();
		this.sink = sink;
	}

	private int firstByte(InputStream input) throws IOException {
		byte[] marker = "\ufeff".getBytes(UTF_8);
		for(int i = 0; i < marker.length; i++) {
			int b = input.read();
			if(b != Byte.toUnsignedInt(marker[i])) {
				for(int j = 0; j < i; j++) append(Byte.toUnsignedInt(marker[j]));
				return b;
			}
		}
		if(!stripInitialBom) throw budget.failure(Reason.SYNTAX);
		return input.read();
	}

	void read(InputStream input) throws IOException {
		for(int b = firstByte(input); b != -1; b = input.read()) {
			if(b == '\r' || b == '\n') {
				if(b == '\r' && input.read() != '\n') throw budget.failure(Reason.SYNTAX);
				if(line.size() == 0) emit();
				else finishLine(b == '\r' ? 2 : 1);
			} else {
				append(b);
			}
		}
		if(line.size() > 0) finishLine(0);
		emit();
	}

	private void append(int b) throws RecordFormatException {
		if(line.size() == 0) {
			if(rows.size() + comments.size() == ConlluStructure.MAX_LINES) {
				throw budget.failure(Reason.LIMIT);
			}
			// A previous line break is internal only once another line starts.
			budget.addBytes(terminator);
		}
		budget.addBytes(1);
		line.write(b);
	}

	private void finishLine(int width) throws RecordFormatException {
		try {
			String value = decoder.decode(ByteBuffer.wrap(line.toByteArray())).toString();
			if(value.startsWith("#")) {
				if(!rows.isEmpty()) throw budget.failure(Reason.SYNTAX);
				comments.add(value);
			} else {
				rows.add(ConlluStructure.parse(value));
			}
		} catch(CharacterCodingException invalid) {
			throw budget.failure(Reason.ENCODING);
		} catch(IllegalArgumentException invalid) {
			throw budget.failure(Reason.SYNTAX);
		}
		line.reset();
		terminator = width;
	}

	private void emit() throws IOException {
		if(comments.isEmpty() && rows.isEmpty()) return;
		var sentence = new ConlluSentence(comments, rows);
		if(!ConlluStructure.valid(sentence)) throw budget.failure(Reason.SYNTAX);
		sink.accept(sentence);
		comments.clear();
		rows.clear();
		terminator = 0;
		budget.nextRecord();
	}
}
