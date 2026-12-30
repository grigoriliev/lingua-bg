package eu.ideya.lingua.bg.interchange;

import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.CharBuffer;
import java.util.List;
import java.util.function.Function;

/** Buffer one validated record before touching the destination. */
final class TextRecordWriter<T> extends RecordSession<T> {
	private final OutputStream output;
	private final Function<T, List<String>> fields;
	private final RecordBudget budget;
	private final boolean csv;
	private final boolean tsv;
	private final Utf8RecordBuffer record;

	TextRecordWriter(
		ResourceFormat<T> format,
		TextFormatOptions options,
		OutputStream output,
		Function<T, List<String>> fields
	) {
		this.output = output;
		this.fields = fields;
		budget = new RecordBudget(format, options);
		record = new Utf8RecordBuffer(budget);
		csv = format == TextFormats.CSV;
		tsv = format == TextFormats.TSV;
	}

	@Override
	protected void writeRecord(T value) throws IOException {
		var row = fields.apply(value);
		for(int i = 0; i < row.size(); i++) {
			if(i > 0) {
				budget.nextField();
				record.append(csv ? ',' : '\t');
			}
			writeField(row.get(i));
		}
		record.writeTo(output);
		output.write('\n');
		budget.nextRecord();
	}

	private void writeField(String value) throws RecordFormatException {
		boolean multiline = value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0;
		if(csv && (multiline || value.indexOf(',') >= 0 || value.indexOf('"') >= 0)) {
			record.append('"');
			int start = 0;
			for(int i = value.indexOf('"'); i >= 0; i = value.indexOf('"', start)) {
				record.encode(CharBuffer.wrap(value, start, i + 1));
				record.append('"');
				start = i + 1;
			}
			record.encode(CharBuffer.wrap(value, start, value.length()));
			record.append('"');
		} else {
			if(multiline || (tsv && value.indexOf('\t') >= 0)) {
				throw budget.failure(Reason.UNREPRESENTABLE);
			}
			record.encode(CharBuffer.wrap(value));
		}
	}
}
