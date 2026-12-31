package eu.ideya.lingua.bg.interchange;

import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;

/** One instance per read or write, independent of the container traversal. */
final class RecordBudget {
	private final String id;
	private final int maxBytes, maxFields;
	private long number = 1;
	private int bytes;
	private int fields = 1;

	RecordBudget(ResourceFormat<?> format, TextFormatOptions options) {
		this(format, options.maxRecordBytes(), options.maxFields());
	}

	RecordBudget(ResourceFormat<?> format, int maxBytes, int maxFields) {
		id = format.id();
		this.maxBytes = maxBytes;
		this.maxFields = maxFields;
	}

	void addBytes(int count) throws RecordFormatException {
		if(count > maxBytes - bytes) throw failure(Reason.LIMIT);
		bytes += count;
	}

	void nextField() throws RecordFormatException {
		if(fields == maxFields) throw failure(Reason.LIMIT);
		fields++;
	}

	void nextRecord() {
		number++;
		bytes = 0;
		fields = 1;
	}

	RecordFormatException failure(Reason reason) {
		return new RecordFormatException(id, number, reason);
	}
}
