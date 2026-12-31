package eu.ideya.lingua.bg.interchange;

import eu.ideya.lingua.bg.interchange.RdfStatement.Blank;
import eu.ideya.lingua.bg.interchange.RdfStatement.Iri;
import eu.ideya.lingua.bg.interchange.RdfStatement.Literal;
import eu.ideya.lingua.bg.interchange.RdfStatement.Scope;
import eu.ideya.lingua.bg.interchange.RdfStatement.Term;
import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.CharBuffer;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Objects;

/** Also used to measure expanded input with one document scope per read. */
final class RdfWriter extends RecordSession<RdfStatement> {
	private final HashMap<Scope, Integer> scopes = new HashMap<>();
	private final boolean quads;
	private final OutputStream output;
	private final RecordBudget budget;
	private final Utf8RecordBuffer buffer;

	RdfWriter(ResourceFormat<RdfStatement> format, RdfFormatOptions options, OutputStream output) {
		quads = format.equals(RdfFormats.NQ);
		this.output = Objects.requireNonNull(output);
		budget = new RecordBudget(format, options.maxRecordBytes(), 1);
		buffer = new Utf8RecordBuffer(budget);
	}

	@Override
	protected void writeRecord(RdfStatement statement) throws IOException {
		if(!quads && statement.graph() != null) throw budget.failure(Reason.UNREPRESENTABLE);
		term(statement.subject());
		term(statement.predicate());
		term(statement.object());
		if(statement.graph() != null) term(statement.graph());
		buffer.append('.');
		buffer.writeTo(output);
		output.write('\n');
		budget.nextRecord();
	}

	private void term(Term term) throws RecordFormatException {
		switch(term) {
			case Iri iri -> iri(iri);
			case Blank blank -> {
				int id = scopes.computeIfAbsent(blank.scope(), key -> scopes.size() + 1);
				if(id > 100_000) throw budget.failure(Reason.LIMIT);
				text("_:");
				text(blank.label(id));
			}
			case Literal literal -> {
				quoted(literal.value());
				if(literal.language() != null) {
					buffer.append('@');
					text(literal.language());
				} else if(!literal.datatype().equals(Literal.STRING)) {
					text("^^");
					iri(literal.datatype());
				}
			}
		}
		buffer.append(' ');
	}

	private void text(String value) throws RecordFormatException {
		buffer.encode(CharBuffer.wrap(value));
	}

	private void iri(Iri iri) throws RecordFormatException {
		buffer.append('<');
		text(iri.value());
		buffer.append('>');
	}

	private void quoted(String value) throws RecordFormatException {
		buffer.append('"');
		int start = 0;
		for(int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			if(c != '"' && c != '\\' && !Character.isISOControl(c)) continue;
			if(i > start) buffer.encode(CharBuffer.wrap(value, start, i));
			buffer.append('\\');
			switch(c) {
				case '"', '\\' -> buffer.append(c);
				case '\n' -> buffer.append('n');
				case '\r' -> buffer.append('r');
				case '\t' -> buffer.append('t');
				default -> text("u" + HexFormat.of().withUpperCase().toHexDigits(c));
			}
			start = i + 1;
		}
		if(start < value.length()) buffer.encode(CharBuffer.wrap(value, start, value.length()));
		buffer.append('"');
	}
}
