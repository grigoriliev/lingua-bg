package eu.ideya.lingua.bg.interchange;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class HunspellRecordTest {
	@Test
	void decodedFieldsMustRoundTrip() {
		var expected = new HunspellDicRecord.Entry("а\\/б/12\tpo:N po:N", "а/б", "12", "po:N po:N");
		assertEquals(expected, HunspellDicRecord.entry("а/б", "12", "po:N po:N"));
		assertEquals(expected, HunspellDicRecord.entry(expected.raw()));
		assertThrows(IllegalArgumentException.class, () ->
			HunspellDicRecord.entry("a st:x", null, null));
		assertThrows(IllegalArgumentException.class, () ->
			HunspellDicRecord.entry("a\\", "A", null));
		assertThrows(IllegalArgumentException.class, () ->
			HunspellDicRecord.entry("a", null, " leading"));
	}

	@Test
	void explicitKinds() {
		String raw = "  PFX\tA Y 01 # note";
		assertEquals("01", HunspellAffRecord.header(raw).count());
		assertEquals(raw, HunspellAffRecord.header(raw).raw());
		assertEquals("01", HunspellAffRecord.rule(raw).add());
		assertThrows(IllegalArgumentException.class, () -> HunspellAffRecord.header("AF 1"));
		assertThrows(IllegalArgumentException.class, () -> HunspellAffRecord.rule("# no"));
	}
}
