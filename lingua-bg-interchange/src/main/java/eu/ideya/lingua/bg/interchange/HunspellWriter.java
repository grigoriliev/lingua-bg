package eu.ideya.lingua.bg.interchange;

import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.CharBuffer;
import java.util.function.Function;

final class HunspellWriter<T> extends RecordSession<T> {
	private final RecordBudget budget;
	private final Utf8RecordBuffer buffer;
	private final HunspellParser<T> parser;
	private final Function<T, String> raw;
	private final OutputStream output;
	private boolean first = true;

	HunspellWriter(
		ResourceFormat<T> key,
		TextFormatOptions options,
		HunspellParser<T> parser,
		Function<T, String> raw,
		OutputStream output
	) {
		budget = new RecordBudget(key, options);
		buffer = new Utf8RecordBuffer(budget);
		this.parser = parser;
		this.raw = raw;
		this.output = output;
	}

	@Override
	protected void writeRecord(T record) throws IOException {
		if(record == null) throw budget.failure(Reason.UNREPRESENTABLE);
		String line = raw.apply(record);
		buffer.encode(CharBuffer.wrap(line));
		try {
			if((first && line.startsWith("\ufeff")) || !record.equals(parser.parse(line))) {
				throw budget.failure(Reason.UNREPRESENTABLE);
			}
		} catch(IllegalArgumentException invalid) {
			throw budget.failure(Reason.UNREPRESENTABLE);
		}
		buffer.writeTo(output);
		output.write('\n');
		budget.nextRecord();
		first = false;
	}

	@Override
	protected void finishEncoding() throws IOException {
		if(!parser.complete()) throw budget.failure(Reason.UNREPRESENTABLE);
	}
}
