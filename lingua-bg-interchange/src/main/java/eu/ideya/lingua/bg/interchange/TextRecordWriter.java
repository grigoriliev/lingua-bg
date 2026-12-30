package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;

import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharsetEncoder;
import java.util.List;
import java.util.function.Function;

/** Buffer one validated record before touching the destination. */
final class TextRecordWriter<T> extends RecordSession<T> {
	private final OutputStream output;
	private final Function<T, List<String>> fields;
	private final RecordBudget budget;
	private final boolean csv;
	private final boolean tsv;
	private final CharsetEncoder encoder = UTF_8.newEncoder();
	private final ByteBuffer chunk = ByteBuffer.allocate(8192);
	private final ByteArrayOutputStream record = new ByteArrayOutputStream();

	TextRecordWriter(
		ResourceFormat<T> format,
		TextFormatOptions options,
		OutputStream output,
		Function<T, List<String>> fields
	) {
		this.output = output;
		this.fields = fields;
		budget = new RecordBudget(format, options);
		csv = format == TextFormats.CSV;
		tsv = format == TextFormats.TSV;
	}

	@Override
	protected void writeRecord(T value) throws IOException {
		var row = fields.apply(value);
		for(int i = 0; i < row.size(); i++) {
			if(i > 0) {
				budget.nextField();
				append(csv ? ',' : '\t');
			}
			writeField(row.get(i));
		}
		record.writeTo(output);
		output.write('\n');
		record.reset();
		budget.nextRecord();
	}

	private void append(int b) throws RecordFormatException {
		budget.addBytes(1);
		record.write(b);
	}

	private void writeField(String value) throws RecordFormatException {
		boolean multiline = value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0;
		if(csv && (multiline || value.indexOf(',') >= 0 || value.indexOf('"') >= 0)) {
			append('"');
			int start = 0;
			for(int i = value.indexOf('"'); i >= 0; i = value.indexOf('"', start)) {
				encode(CharBuffer.wrap(value, start, i + 1));
				append('"');
				start = i + 1;
			}
			encode(CharBuffer.wrap(value, start, value.length()));
			append('"');
		} else {
			if(multiline || (tsv && value.indexOf('\t') >= 0)) {
				throw budget.failure(Reason.UNREPRESENTABLE);
			}
			encode(CharBuffer.wrap(value));
		}
	}

	private void encode(CharBuffer chars) throws RecordFormatException {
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
