# LinguaBG Core

Core utilities for managing, structuring, and accessing Bulgarian linguistic data.

## Bulgarian stress

Use `BulgarianStress.analyze` on Java 11 or later to compare spellings
while keeping the stress positions supplied by the source.

```java
import eu.ideya.lingua.bg.core.BulgarianStress;

class StressExample {
	public static void main(String[] args) {
		for (String spelling : new String[]{"въ́лна", "вълна́"}) {
			var result = BulgarianStress.analyze(spelling);
			System.out.println(result.comparisonSpelling() + " " + result.positions());
		}
	}
}
```

```text
вълна [1]
вълна [2]
```

The immutable result preserves the exact input in `original()`. Supply one
non-null string, including any spaces. Empty input is valid. The analysis
neither splits the text nor predicts missing stress. Dictionary lookup
remains exact. Pass `comparisonSpelling()` explicitly to search by that key.

The key is case-sensitive NFC. The first acute or grave on each vowel is
removed, and `positions()` lists those vowels in reading order, counting
from 1 across а е и о у ъ ю я and their capitals. In `майка́`, й consumes
no position, so the result is `[2]`. For standalone ѝ or Ѝ, including
decomposed spellings, `isStandaloneGraveI()` is true, the key keeps the
grave and both lists are empty. In `мѝр` the grave marks vowel 1.

Inspect `malformedMarks()` before grouping. An accent without a vowel
(`MISPLACED`) or an extra accent on one vowel (`REPEATED`) stays in the
key, which can then resemble a valid stressed spelling. Analyze the
original each time. Each diagnostic gives the accent via `codePoint()`,
its `reason()` and its zero-based `nfdCodePointIndex()` in the NFD input.
This index counts Unicode code points and cannot reliably index the
original Java string.
