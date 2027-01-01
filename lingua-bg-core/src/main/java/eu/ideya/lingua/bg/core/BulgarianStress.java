package eu.ideya.lingua.bg.core;

import static java.text.Normalizer.Form.NFC;
import static java.text.Normalizer.Form.NFD;
import static java.text.Normalizer.normalize;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Immutable evidence of stress marks supplied in one Bulgarian spelling. */
public final class BulgarianStress {
	private static final String VOWELS = "аеиоуъюяАЕИОУЪЮЯ";

	private final String original;
	private final String comparisonSpelling;
	private final List<Integer> positions;
	private final boolean standaloneGraveI;
	private final List<MalformedMark> malformedMarks;

	private BulgarianStress(
		String original,
		String comparisonSpelling,
		List<Integer> positions,
		boolean standaloneGraveI,
		List<MalformedMark> malformedMarks
	) {
		this.original = original;
		this.comparisonSpelling = comparisonSpelling;
		this.positions = List.copyOf(positions);
		this.standaloneGraveI = standaloneGraveI;
		this.malformedMarks = List.copyOf(malformedMarks);
	}

	/**
	 * Analyzes the entire spelling without trimming, splitting or inferring stress.
	 * The first acute or grave on each Bulgarian vowel marks that vowel, except
	 * when the whole spelling is canonically equivalent to ѝ or Ѝ.
	 *
	 * @param spelling any non-null string, including the empty string
	 * @return an independent analysis
	 * @throws NullPointerException if spelling is null
	 */
	public static BulgarianStress analyze(String spelling) {
		String nfd = normalize(Objects.requireNonNull(spelling), NFD);
		if (nfd.equals("и\u0300") || nfd.equals("И\u0300")) {
			return new BulgarianStress(spelling, normalize(nfd, NFC), List.of(), true, List.of());
		}

		int[] points = nfd.codePoints().toArray();
		StringBuilder key = new StringBuilder(nfd.length());
		List<Integer> positions = new ArrayList<>();
		List<MalformedMark> malformed = new ArrayList<>();
		int vowelNumber = 0;
		int start = 0;
		while (start < points.length) {
			int end = start + 1;
			while (end < points.length && isMark(points[end])) end++;

			boolean vowel = isVowel(points, start, end);
			if (vowel) vowelNumber++;
			boolean marked = false;
			for (int i = start; i < end; i++) {
				int point = points[i];
				if (isAccent(point)) {
					if (vowel && !marked) {
						positions.add(vowelNumber);
						marked = true;
						continue;
					}
					Reason reason = vowel ? Reason.REPEATED : Reason.MISPLACED;
					malformed.add(new MalformedMark(point, i, reason));
				}
				key.appendCodePoint(point);
			}
			start = end;
		}
		return new BulgarianStress(spelling, normalize(key, NFC), positions, false, malformed);
	}

	private static boolean isMark(int point) {
		int type = Character.getType(point);
		return type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK ||
			type == Character.ENCLOSING_MARK;
	}

	private static boolean isAccent(int point) {
		return point == 0x0301 || point == 0x0300;
	}

	private static boolean isVowel(int[] points, int start, int end) {
		if (isMark(points[start])) return false;
		if (end == start + 1) return VOWELS.indexOf(points[start]) >= 0;

		// Restore letters such as й (и + breve) before numbering vowels.
		StringBuilder group = new StringBuilder();
		for (int i = start; i < end; i++) {
			if (!isAccent(points[i])) group.appendCodePoint(points[i]);
		}
		return VOWELS.indexOf(normalize(group, NFC).codePointAt(0)) >= 0;
	}

	/** @return the exact supplied string */
	public String original() {
		return original;
	}

	/** @return case-sensitive NFC with only valid lexical stress marks removed */
	public String comparisonSpelling() {
		return comparisonSpelling;
	}

	/** @return immutable one-based numbers of marked vowels in reading order */
	public List<Integer> positions() {
		return positions;
	}

	/** @return whether the whole spelling is canonically equivalent to ѝ or Ѝ */
	public boolean isStandaloneGraveI() {
		return standaloneGraveI;
	}

	/** @return immutable diagnostics in NFD input order for accents retained as errors */
	public List<MalformedMark> malformedMarks() {
		return malformedMarks;
	}

	/** Why an accent could not contribute a position. */
	public enum Reason {
		/** The accent has no Bulgarian vowel base. */
		MISPLACED,
		/** Another accent already marked the same vowel. */
		REPEATED
	}

	/** An acute or grave retained in the comparison spelling. */
	public static final class MalformedMark {
		private final int codePoint;
		private final int nfdCodePointIndex;
		private final Reason reason;

		private MalformedMark(int codePoint, int nfdCodePointIndex, Reason reason) {
			this.codePoint = codePoint;
			this.nfdCodePointIndex = nfdCodePointIndex;
			this.reason = reason;
		}

		/** @return U+0301 (acute) or U+0300 (grave) as an integer */
		public int codePoint() {
			return codePoint;
		}

		/**
		 * @return zero-based code point index in the NFD input, which can differ
		 * from a UTF-16 offset in the original spelling
		 */
		public int nfdCodePointIndex() {
			return nfdCodePointIndex;
		}

		/** @return the reason this accent was retained */
		public Reason reason() {
			return reason;
		}

		@Override
		public boolean equals(Object other) {
			if (!(other instanceof MalformedMark)) return false;
			MalformedMark mark = (MalformedMark) other;
			return codePoint == mark.codePoint && nfdCodePointIndex == mark.nfdCodePointIndex &&
				reason == mark.reason;
		}

		@Override
		public int hashCode() {
			return Objects.hash(codePoint, nfdCodePointIndex, reason);
		}
	}
}
