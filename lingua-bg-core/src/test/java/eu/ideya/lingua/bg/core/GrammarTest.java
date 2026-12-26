package eu.ideya.lingua.bg.core;

import static eu.ideya.lingua.bg.core.GrammaticalLabel.encodeNumber;
import static eu.ideya.lingua.bg.core.GrammaticalLabel.getGender;
import static eu.ideya.lingua.bg.core.GrammaticalLabel.getPerson;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ideya.lingua.bg.core.GrammaticalLabel.Gender;
import eu.ideya.lingua.bg.core.GrammaticalLabel.Person;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GrammarTest {
	@Test
	void typeBoundariesAndSuffixBits() {
		assertEquals(0x00800000, BgGrammarType.getTypeId("1"));
		assertEquals(0x00a00000, BgGrammarType.getTypeId("1a"));
		assertEquals(0x00c00000, BgGrammarType.getTypeId("1b"));
		assertEquals(0x68600000, BgGrammarType.getTypeId("208c"));
		assertEquals("208c", BgGrammarType.getTypeById(0x68600000));
		for (String invalid : new String[]{"0", "209", "1z", "x"}) {
			assertEquals(-1, BgGrammarType.getTypeId(invalid), invalid);
		}
	}

	@ParameterizedTest
	@CsvSource({
		"40, Ncfs, 335544338, Ncfs--",
		"76, Afs, 637534226, Afs-",
		"90, Ppe-os1, 754975376, Pp--os1--",
		"131, Mcms, 1098907793, Mcms-",
		"142, Vxitf-r1s, 1191445648, Vxitf-r1s"
	})
	void packedLabels(String type, String input, int uid, String rendered) {
		int typeId = BgGrammarType.getTypeId(type);
		assertEquals(uid, BTBUtils.getGrammLabelUid(input, typeId));
		assertEquals(typeId, BgGrammarType.getTypeId(uid));
		assertEquals(rendered, BTBUtils.getTag(uid));
		assertEquals(uid, BTBUtils.getGrammLabelUid(rendered, typeId));
	}

	@Test
	void replacingNumberOnlyChangesNumberBits() {
		int plural = encodeNumber(335544338, GrammaticalLabel.Number.PLURAL);
		assertEquals(335544354, plural);
		assertEquals(Gender.FEMININE, getGender(plural));
		assertEquals("Ncfp--", BTBUtils.getTag(plural));
	}

	@Test
	void wildcardComparisonAndRequiredFeatures() {
		assertFalse(BTBUtils.differentTags("N-f", "Ncfp--"));
		assertFalse(BTBUtils.differentTags("Ncfp--", "N-f"));
		assertTrue(BTBUtils.differentTags("Ncfs", "Ncfp"));
		assertFalse(BTBUtils.differentTags("Nc", "Ncfp"));
		assertFalse(BTBUtils.hasFeatures("Nc", "Ncfp"));
		assertTrue(BTBUtils.hasFeatures("Ncfp", "N-f"));
		assertFalse(BTBUtils.hasFeatures("N-f", "Ncf"));
	}

	@Test
	void persistedVerbAnalyses() {
		for (int uid : new int[]{1518603920, 1518866192, 1518866320}) {
			assertEquals(181, BgGrammarType.getCodeById(uid));
		}
		assertEquals(Person.FIRST, getPerson(1518603920));
		assertEquals(Person.SECOND, getPerson(1518866192));
		assertEquals(Person.THIRD, getPerson(1518866320));
	}
}
