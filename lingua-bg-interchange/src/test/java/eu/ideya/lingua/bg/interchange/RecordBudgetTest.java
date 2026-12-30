package eu.ideya.lingua.bg.interchange;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import org.junit.jupiter.api.Test;

class RecordBudgetTest {
	@Test
	void boundsResetOnEachRecordAndCall() throws Exception {
		var options = new TextFormatOptions(false, 5, 2);
		var budget = new RecordBudget(TextFormats.CSV, options);
		budget.addBytes(5);
		budget.nextField();
		budget.nextRecord();
		budget.nextField();
		budget.addBytes(5);
		var bytes = assertThrows(RecordFormatException.class, () -> budget.addBytes(1));
		assertEquals("csv", bytes.formatId());
		assertEquals(2, bytes.recordNumber());
		assertEquals(Reason.LIMIT, bytes.reason());
		assertEquals("csv record 2: LIMIT", bytes.getMessage());

		var fresh = new RecordBudget(TextFormats.TSV, options);
		fresh.nextField();
		var fields = assertThrows(RecordFormatException.class, fresh::nextField);
		assertEquals("tsv record 1: LIMIT", fields.getMessage());
	}
}
