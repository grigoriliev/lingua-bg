package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;

import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharsetEncoder;

/** Strict incremental encoding of one bounded record before publication. */
final class Utf8RecordBuffer {
	private final RecordBudget budget;
	private final CharsetEncoder encoder = UTF_8.newEncoder();
	private final ByteBuffer chunk = ByteBuffer.allocate(8192);
	private final ByteArrayOutputStream record = new ByteArrayOutputStream();

	Utf8RecordBuffer(RecordBudget budget) {
		this.budget = budget;
	}

	void writeTo(OutputStream output) throws IOException {
		record.writeTo(output);
		record.reset();
	}

	void append(int b) throws RecordFormatException {
		budget.addBytes(1);
		record.write(b);
	}

	void encode(CharBuffer chars) throws RecordFormatException {
		encoder.reset();
		while(true) {
			chunk.clear();
			var result = encoder.encode(chars, chunk, true);
			if(result.isError()) throw budget.failure(Reason.ENCODING);
			budget.addBytes(chunk.position());
			record.write(chunk.array(), 0, chunk.position());
			if(result.isUnderflow()) return; // UTF-8 has no trailing shift sequence.
		}
	}
}
