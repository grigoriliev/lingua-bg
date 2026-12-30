package eu.ideya.lingua.bg.interchange;

import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.CharBuffer;

final class ConlluWriter extends RecordSession<ConlluSentence> {
	private final RecordBudget budget;
	private final Utf8RecordBuffer record;
	private final OutputStream output;

	ConlluWriter(TextFormatOptions options, OutputStream output) {
		budget = new RecordBudget(ConlluFormats.CONLLU, options);
		record = new Utf8RecordBuffer(budget);
		this.output = output;
	}

	@Override
	protected void writeRecord(ConlluSentence sentence) throws IOException {
		if(sentence.comments().size() > ConlluStructure.MAX_LINES - sentence.rows().size()) {
			throw budget.failure(Reason.LIMIT);
		}
		for(String comment : sentence.comments()) {
			record.encode(CharBuffer.wrap(comment));
			record.append('\n');
		}
		boolean first = true;
		for(var row : sentence.rows()) {
			if(!first) record.append('\n');
			first = false;
			var fields = row.fields();
			for(int i = 0; i < fields.size(); i++) {
				if(i > 0) record.append('\t');
				record.encode(CharBuffer.wrap(fields.get(i)));
			}
		}
		if(!ConlluStructure.valid(sentence)) throw budget.failure(Reason.UNREPRESENTABLE);
		record.writeTo(output);
		output.write('\n');
		output.write('\n');
		budget.nextRecord();
	}
}
