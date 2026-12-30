package eu.ideya.lingua.bg.interchange;

import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Objects;

/** Frame only fully validated records. Finish belongs to the entire producer. */
final class JsonRecordWriter extends RecordSession<JsonValue> {
	private final JsonFraming framing;
	private final JsonFormatOptions options;
	private final OutputStream output;
	private ByteArrayOutputStream document;
	private long number = 1;

	JsonRecordWriter(JsonFraming framing, JsonFormatOptions options, OutputStream output) {
		this.framing = framing;
		this.options = options;
		this.output = Objects.requireNonNull(output);
	}

	@Override
	protected void writeRecord(JsonValue value) throws IOException {
		if(document != null) throw cardinality();
		var bytes = new JsonCodec(framing.id, number, options).encode(value);
		switch(framing) {
			case DOCUMENT -> document = bytes;
			case ARRAY -> {
				output.write(number == 1 ? '[' : ',');
				bytes.writeTo(output);
			}
			case LINES -> {
				bytes.writeTo(output);
				output.write('\n');
			}
		}
		number++;
	}

	@Override
	protected void finishEncoding() throws IOException {
		switch(framing) {
			case DOCUMENT -> {
				if(document == null) throw cardinality();
				document.writeTo(output);
			}
			case ARRAY -> {
				if(number == 1) output.write('[');
				output.write(']');
			}
			case LINES -> {}
		}
	}

	private RecordFormatException cardinality() {
		return new RecordFormatException(framing.id, number, Reason.UNREPRESENTABLE);
	}

	@Override
	protected void release() {
		document = null;
	}
}
