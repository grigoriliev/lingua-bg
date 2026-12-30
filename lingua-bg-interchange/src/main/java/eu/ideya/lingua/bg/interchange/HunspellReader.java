package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;

import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;

final class HunspellReader<T> {
	private final RecordBudget budget;
	private final HunspellParser<T> parser;
	private final CharsetDecoder decoder = UTF_8.newDecoder();
	private final ByteArrayOutputStream line = new ByteArrayOutputStream();
	private final boolean stripInitialBom;

	HunspellReader(ResourceFormat<T> key, TextFormatOptions options, HunspellParser<T> parser) {
		budget = new RecordBudget(key, options);
		stripInitialBom = options.stripInitialBom();
		this.parser = parser;
	}

	void read(InputStream input, RecordConsumer<? super T> sink) throws IOException {
		int b = initial(input, stripInitialBom);
		while(b != -1) {
			if(b == '\r' || b == '\n') {
				if(b == '\r' && input.read() != '\n') throw budget.failure(Reason.SYNTAX);
				sink.accept(decode());
				budget.nextRecord();
				line.reset();
			} else {
				append(b);
			}
			b = input.read();
		}
		if(line.size() > 0) {
			sink.accept(decode());
			budget.nextRecord();
		}
		if(!parser.complete()) throw budget.failure(Reason.SYNTAX);
	}

	// Probe only a matching prefix. Never read past a terminator before delivery.
	private int initial(InputStream input, boolean allowMarker) throws IOException {
		byte[] marker = "\ufeff".getBytes(UTF_8);
		for(int i = 0; i < marker.length; i++) {
			int b = input.read();
			if(b != Byte.toUnsignedInt(marker[i])) {
				for(int j = 0; j < i; j++) append(marker[j]);
				return b;
			}
		}
		if(!allowMarker) throw budget.failure(Reason.SYNTAX);
		return initial(input, false);
	}

	private void append(int b) throws RecordFormatException {
		budget.addBytes(1);
		line.write(b);
	}

	private T decode() throws RecordFormatException {
		try {
			return parser.parse(decoder.decode(ByteBuffer.wrap(line.toByteArray())).toString());
		} catch(CharacterCodingException invalid) {
			throw budget.failure(Reason.ENCODING);
		} catch(IllegalArgumentException invalid) {
			throw budget.failure(Reason.SYNTAX);
		}
	}
}
