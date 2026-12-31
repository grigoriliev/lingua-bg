package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;

import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Map;
import java.util.Objects;

final class XmlWriter extends RecordSession<XmlElement> {
	private final XmlFormatOptions options;
	private final OutputStream output;
	private byte[] document;
	private String end;
	private long number = 1;

	XmlWriter(XmlFormatOptions options, OutputStream output) {
		this.options = options;
		this.output = Objects.requireNonNull(output);
	}

	private void openWrapper() throws IOException {
		if(end != null) return;
		var tag = new StringBuilder();
		end = new XmlEncoding(number, 2 * XmlEncoding.MARKUP, tag)
			.start(options.wrapper(), Map.of());
		output.write(tag.toString().getBytes(UTF_8));
	}

	@Override
	protected void writeRecord(XmlElement record) throws IOException {
		if(document != null) throw cardinality();
		var buffer = new StringBuilder();
		boolean wrapped = options.wrapper() != null;
		new XmlEncoding(number, options.maxRecordBytes(), buffer)
			.write(record, options.maxDepth() - (wrapped ? 1 : 0));
		byte[] bytes = buffer.toString().getBytes(UTF_8);
		if(wrapped) {
			openWrapper();
			output.write(bytes);
		} else {
			document = bytes;
		}
		number++;
	}

	@Override
	protected void finishEncoding() throws IOException {
		if(options.wrapper() != null) {
			openWrapper();
			output.write(end.getBytes(UTF_8));
		} else {
			if(document == null) throw cardinality();
			output.write(document);
		}
	}

	private RecordFormatException cardinality() {
		return new RecordFormatException("xml", number, Reason.UNREPRESENTABLE);
	}

	@Override
	protected void release() {
		document = null;
		end = null;
	}
}
