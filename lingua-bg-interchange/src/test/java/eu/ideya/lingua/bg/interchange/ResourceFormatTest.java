package eu.ideya.lingua.bg.interchange;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ResourceFormatTest {
	private record Word(String spelling) {}

	@Test
	void identifiesClientRecord() {
		var format = new ResourceFormat<>("words-1", Word.class);
		assertEquals("words-1", format.id());
		assertEquals(Word.class, format.recordType());
	}
}
