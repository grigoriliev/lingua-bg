package eu.ideya.lingua.bg.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ideya.lingua.bg.core.util.StressUtils;
import org.junit.jupiter.api.Test;

class StressUtilsTest {
	@Test
	void nullAndEmpty() {
		assertThrows(NullPointerException.class, () -> StressUtils.containsStress(null));
		assertThrows(NullPointerException.class, () -> StressUtils.stressCount(null));
		assertThrows(NullPointerException.class, () -> StressUtils.hasExactlyOneStress(null));
		assertThrows(
			NullPointerException.class, () -> StressUtils.containsBulgarianPrecomposedStress(null)
		);
		for (String input : new String[]{null, ""}) {
			assertTrue(StressUtils.findStressedLetterIndex(input).isEmpty());
			assertTrue(StressUtils.findStressedLetter(input).isEmpty());
		}
		assertFalse(StressUtils.containsStress(""));
		assertEquals(0, StressUtils.stressCount(""));
		assertFalse(StressUtils.hasExactlyOneStress(""));
		assertFalse(StressUtils.containsBulgarianPrecomposedStress(""));
	}

	@Test
	void standaloneGraveI() {
		for (String input : new String[]{"ѝ", "и\u0300"}) {
			assertTrue(StressUtils.containsStress(input));
			assertEquals(1, StressUtils.stressCount(input));
			assertEquals(0, StressUtils.findStressedLetterIndex(input).orElseThrow());
			assertEquals(
				input.substring(0, 1), StressUtils.findStressedLetter(input).orElseThrow()
			);
		}
		assertTrue(StressUtils.containsBulgarianPrecomposedStress("ѝ"));
		assertFalse(StressUtils.containsBulgarianPrecomposedStress("и\u0300"));
	}

	@Test
	void rawMarksAndFirstUtf16Offset() {
		assertTrue(StressUtils.hasExactlyOneStress("к\u0301"));
		String input = "😀к\u0301\u0300а\u0301";
		assertEquals(3, StressUtils.stressCount(input));
		assertFalse(StressUtils.hasExactlyOneStress(input));
		assertEquals(2, StressUtils.findStressedLetterIndex(input).orElseThrow());
		assertEquals("к", StressUtils.findStressedLetter(input).orElseThrow());
	}
}
