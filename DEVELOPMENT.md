# Development and verification

## Build from the repository root

VERIFIED — [Core](lingua-bg-core/pom.xml), [Audit](lingua-bg-audit/pom.xml) and [Interchange](lingua-bg-interchange/pom.xml) are separate Maven projects under eu.ideya.lingua.bg at 0.1.0-SNAPSHOT. The root POM aggregates all three projects without parent inheritance. Each uses src/main/java including module-info.java. Core and Audit have src/main/resources. No tracked tests, generated sources, CI scripts or example datasets at c3c7330.

| Component | Production / test release | Compiler plugin | Javadoc / Site |
| --- | --- | --- | --- |
| Core | 11 / 25 | 3.16.0 | 3.12.0 / 3.22.0 |
| Audit | 25 / 25 | 3.16.0 | 3.12.0 / 3.22.0 |
| Interchange | 25 / 25 | 3.16.0 | 3.12.0 / 3.22.0 |

Set JAVA_HOME to a full JDK 25 and put its bin directory first on PATH. Check that java, javac and Maven all report Java 25. All three projects use UTF-8 and follow Simplicity's separate `maven.compiler.release` and `maven.compiler.testRelease` settings. Maven uses the selected JVM for tests. The release properties control compilation only.

Core uses `--release 11` to enforce Java 11 language and platform API limits (class file major 55). Verify dependencies separately on Java 11. Audit uses Jena 6.4.0 and requires Java 25 or later. Audit, Interchange and all tests emit Java 25 classes (major 69). These builds were verified with Maven 3.9.9.

All three module POMs pin the same Compiler, Enforcer, Javadoc and Site plugin versions. Update all three POMs together. [Jena 6 requires Java 21](https://jena.apache.org/download/index.html).

For Interchange alone, run `mvn -f lingua-bg-interchange/pom.xml clean verify` or `mvn -pl lingua-bg-interchange -am clean verify`. Both run self-contained JUnit tests and fail if none run. Neither needs Simplicity or installed Lingua-BG artifacts.

For the full reactor, resolve eu.ideya:simplicity:0.1.0-SNAPSHOT first. The example uses an existing sibling checkout (verified at 4aa248c). Core needs the protected resolver constructor introduced in Simplicity commit 4aa248c at build time and runtime. Refresh older snapshots even if their version matches. Maven needs repository access for uncached plugins and dependencies.

```sh
java -version
javac -version
mvn -version
mvn -f ../simplicity/pom.xml install
mvn clean verify
```

The reactor uses matching Core and Interchange from this build without installing them. For Core alone run `mvn -pl lingua-bg-core clean verify`. For Audit with its reactor prerequisites run `mvn -pl lingua-bg-audit -am clean verify`.

Run `mvn install` from the root before the smoke checks below. This installs the aggregator POM and all three modules locally so the separate Audit classpath command sees current Core and Interchange. The root POM explicitly skips deployment. Module deployment profiles remain independent.

For standalone builds after installing Simplicity, use the following sequence.

```sh
mvn -f lingua-bg-core/pom.xml clean install
mvn -f lingua-bg-interchange/pom.xml clean install
mvn -f lingua-bg-audit/pom.xml clean verify
```

For standalone Audit builds, install matching Core and Interchange again after changes and regenerate runtime paths. Use `mvn -f lingua-bg-core/pom.xml test` or `mvn -f lingua-bg-audit/pom.xml test` for the individual test phase. Both full builds already run it. No test profiles, external test services, required application environment variables, coverage gate or configured static analysis. Enforcer 3.7.0 is declared without a bound rule execution. Mutable snapshots and lifecycle defaults limit reproducibility. Build output goes in each target/ and can appear as untracked files.

## Core characterization tests

Run `mvn -f lingua-bg-core/pom.xml test` for the whole suite. Run
`mvn -f lingua-bg-core/pom.xml test -Dgroups=known-defect` to isolate
late-form traversal and asymmetric BTB parsing. These cases run by default
and record current limitations. PersistenceTest uses separate JVMs to verify
that entries created after snapshot restoration receive fresh IDs.

When a fix changes an observation, review the intended behavior and its
compatibility impact. Move the corrected case into the appropriate regression
suite and update the documentation and affected specification. See the
[fixture notes](lingua-bg-core/src/test/resources/README.md) before replacing
any baseline data.

## Audit characterization tests

Run `mvn -pl lingua-bg-audit -am test` on JDK 25. Check the Surefire summaries
for AuditCallerTest and AuditCliTest. Audit fails verification if no tests run
or an assertion fails. Maven supplies the reactor Core, Interchange and runtime dependencies.
The tests compile an external Java caller and launch the CLI in separate JVMs
on the classpath and module path. They need no external data. Review the
[fixture notes](lingua-bg-audit/src/test/resources/README.md) before changing
an expected result. Repeat the packaged checks below after verification.

Audit also tests manifest loading, authorization, failure privacy and
[local inspection](lingua-bg-audit/README.md#local-inspection). Verify the
four packaged examples with a Draft 2020-12 validator against
`lingua-bg-audit/src/main/resources/source/manifest-v1.schema.json`.
Only invalid.json should fail. Run the two Java examples and both CLI
pairs in the Audit guide after standalone verification. Check the JAR for
the schema and the runtime path for Gson 2.15.0.

## Smoke checks

VERIFIED — The Core checks exercise both the classpath and module path. For changes to exports or dependencies, also check named module compilation and downstream access. Run from the root after the builds.

```sh
mvn -f lingua-bg-audit/pom.xml dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=target/cp.txt
cp_file=lingua-bg-audit/target/cp.txt
cat > lingua-bg-audit/target/sample.ttl <<'TTL'
@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
<urn:book> rdfs:label "книга"@bg, "book"@en, "plain" .
<urn:two> rdfs:label "две"@bg .
TTL
java -cp "lingua-bg-audit/target/lingua-bg-audit-0.1.0-SNAPSHOT.jar:$(cat "$cp_file")" \
  eu.ideya.lingua.bg.audit.LinguaBGAudit -i lingua-bg-audit/target/sample.ttl -f ttl
```

Expect `Audit: rdf.labels`, a blank line, then an empty language key with count 1, bg with 2 and en with 1. An empty Turtle file produces the heading and blank line only. Repeat with -f freedict for status 3. An unknown audit alone can return 0 without reading input. Check actual metrics as well as status.

For a modular Audit launch, keep only JARs from the generated classpath and resolve all modules so Jena can load runtime dependencies such as SLF4J.

```sh
jars=$(tr ':' '\n' < "$cp_file" | grep '\.jar$' | paste -sd:)
java --add-modules ALL-MODULE-PATH \
  --module-path "lingua-bg-audit/target/lingua-bg-audit-0.1.0-SNAPSHOT.jar:$jars" \
  -m eu.ideya.lingua.bg.audit/eu.ideya.lingua.bg.audit.LinguaBGAudit \
  -i lingua-bg-audit/target/sample.ttl -f ttl
```

For Core, save this example as lingua-bg-core/target/Check.java.

```java
package smoke;

import eu.ideya.lingua.bg.core.BTBUtils;
import eu.ideya.lingua.bg.core.BgDictionary;
import eu.ideya.lingua.bg.core.BulgarianStress;
import eu.ideya.lingua.bg.core.I18n;
import eu.ideya.lingua.bg.core.WordEntry;
import java.util.List;

class Check {
	public static void main(String[] args) throws Exception {
		BgDictionary d = new BgDictionary();
		int singular = BTBUtils.getGrammLabelUid("Ncfs");
		WordEntry lemma = d.addWord("книга", singular, -1);
		WordEntry first = d.addWord("книги", BTBUtils.getGrammLabelUid("Ncfp"), lemma.id);
		assert d.findLemmas("книги")[0] == lemma;
		assert d.getLemmas("книги").length == 0;
		assert d.addWord("книга", singular, -1) == null;
		assert d.getTokenCount() == 2;
		WordEntry second = d.addWord("книгата", BTBUtils.getGrammLabelUid("Ncfsd"), lemma.id);
		WordEntry[] forms = d.getLexemes("книга")[0].forms;
		assert forms.length == 2 && forms[0] == first && forms[1] == second;
		assert d.findLemmas("книга")[0] == lemma;
		I18n text = I18n.getInstance();
		assert "Lemma".equals(text.getLabel("WordEntry.lemma"));
		text.setCurrentLocale("bg", "BG");
		assert "Lemma".equals(text.getLabel("WordEntry.lemma"));

		var firstStress = BulgarianStress.analyze("въ́лна");
		var lastStress = BulgarianStress.analyze("вълна́");
		assert firstStress.comparisonSpelling().equals("вълна");
		assert lastStress.comparisonSpelling().equals("вълна");
		assert firstStress.positions().equals(List.of(1));
		assert lastStress.positions().equals(List.of(2));
		for (String input : List.of("ѝ", "и\u0300")) {
			var result = BulgarianStress.analyze(input);
			assert result.original().equals(input);
			assert result.isStandaloneGraveI() && result.comparisonSpelling().equals("ѝ");
			assert result.positions().isEmpty() && result.malformedMarks().isEmpty();
		}
		for (String input : List.of("майка́", "маи\u0306ка\u0301")) {
			var result = BulgarianStress.analyze(input);
			assert result.comparisonSpelling().equals("майка");
			assert result.positions().equals(List.of(2)) && result.malformedMarks().isEmpty();
		}
		var mixed = BulgarianStress.analyze("😀й\u0301а\u0301\u0300");
		assert mixed.comparisonSpelling().equals("😀й\u0301а\u0300");
		assert mixed.positions().equals(List.of(1));
		var marks = mixed.malformedMarks();
		assert marks.size() == 2;
		assert marks.get(0).reason() == BulgarianStress.Reason.MISPLACED;
		assert marks.get(0).nfdCodePointIndex() == 3;
		assert marks.get(1).reason() == BulgarianStress.Reason.REPEATED;
		assert marks.get(1).nfdCodePointIndex() == 6;
	}
}
```

Set JAVA11_HOME, JAVA17_HOME and JAVA21_HOME to compatible runtime installations. Compile the consumer on JDK 25 for both the classpath and a named module and run it against the packaged Core JAR and its own dependencies on all four runtimes.

```sh
mvn -f lingua-bg-core/pom.xml dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=target/cp.txt
dir=lingua-bg-core/target
cp="$dir/lingua-bg-core-0.1.0-SNAPSHOT.jar:$(cat "$dir/cp.txt")"
javac --release 11 -encoding UTF-8 -cp "$cp" -d "$dir/plain" "$dir/Check.java"
echo 'module smoke { requires eu.ideya.lingua.bg.core; }' > "$dir/module-info.java"
javac --release 11 -encoding UTF-8 --module-path "$cp" -d "$dir/named" \
  "$dir/module-info.java" "$dir/Check.java"
for runtime in "$JAVA11_HOME" "$JAVA17_HOME" "$JAVA21_HOME" "$JAVA_HOME"; do
    "$runtime/bin/java" -ea -cp "$dir/plain:$cp" smoke.Check
    "$runtime/bin/java" -ea --module-path "$dir/named:$cp" -m smoke/smoke.Check
done
```

Core supplies its own bundle resolver to Simplicity. All runs should load the root labels after switching to bg_BG without opening the resource package.

Duplicate diagnostics are expected. Successful assertions produce no summary. These manual checks exercise packaged consumers separately from the Core JUnit Jupiter suite. Core runs the self-contained tests on JDK 25 during Maven test and fails if none are discovered.

### Interchange smoke checks

Run the [Interchange launch examples](lingua-bg-interchange/README.md) with the full Maven runtime path, including Commons Compress, XZ, Commons IO, Codec, Lang, Commons CLI, Woodstox 7.1.1, Stax2 API 4.2.2, Gson 2.15.0, Error Prone annotations, RDF4J Rio 6.1.0 and SLF4J 2.0.20 with one provider. Check automatic module names again after upgrades. Compare classpath and module-path help, the twelve `formats` lines (`conllu read,write`, `csv read,write`, `hunspell-aff read,write`, `hunspell-dic read,write`, `json read,write`, `jsonl read,write`, `nq read,write`, `nt read,write`, `text read,write`, `tsv read,write`, `ttl read,write`, `xml read,write`) and the XZ inspection and listing. Check status 0 and empty standard error. Compile the example clients in a separate named module and run custom registration, the generated TSV archive example and both transfers in `Transfer.java`. Run `Combine.java` and check for `["и","ѝ","и"]` without a newline. Run the developer guide JSON example on JDK 25. Compare the CSV quoting and the ordered nonempty fields from the two archive members with the documented output. The container tests generate synthetic files in temporary directories, including ZIP capacity cases above 64 MiB.

Check incremental delivery in a separate JVM after compiling the tests.
The producer emits 100000 distinct strings of at least 1024 ASCII characters.
The destination verifies the order, discards each string and prints `100000`.

```sh
mvn -f lingua-bg-interchange/pom.xml test-compile
dir=lingua-bg-interchange/target
java -Xmx16m -cp "$dir/test-classes:$dir/classes" eu.ideya.lingua.bg.interchange.PipelineHeapCheck
```

### JSON streaming heap check

With JDK 25, run from the root. The probe generates over 31 MiB each of
JSON Lines and array input, checks for output before each subsequent record
and discards the bytes. Expect two lines of `32000`. Document mode instead
buffers the complete bounded document, including its decoded value tree.

```sh
mvn -f lingua-bg-interchange/pom.xml test-compile dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=target/cp.txt
dir=lingua-bg-interchange/target
java -Xmx16m -cp "$dir/test-classes:$dir/classes:$(cat "$dir/cp.txt")" eu.ideya.lingua.bg.interchange.JsonHeapCheck
```

### Extraction heap check

Run on JDK 25 from the root. The probe generates over 31 MiB of text,
discards both streams and checks delivery before the next transform.
Expect `SUMMARY 32000` and `RECORDS 32000`. The runner keeps counters and
one active range. Allow separate space for codec buffers, settings, container
limits (especially embedded ZIPs) and anything the transform retains.

```sh
mvn -f lingua-bg-interchange/pom.xml test-compile dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=target/cp.txt
dir=lingua-bg-interchange/target
java -Xmx16m -cp "$dir/test-classes:$dir/classes:$(cat "$dir/cp.txt")" eu.ideya.lingua.bg.interchange.ExtractionHeapCheck
```

### Resource profile checks

Run the [Java example](lingua-bg-interchange/DEVELOPER_GUIDE.md#run-a-resource-profile)
and [extract command](lingua-bg-interchange/README.md#extract-command) with
fresh destinations. Compare exact data, configuration digest and totals on
both launch paths. Expect separate run IDs. Repeat with `--records` to check
header filtering. Help and usage include `extract`. Help includes XML, both Hunspell formats and all three RDF formats. Include java.xml in runtime images. Run the developer guide XML round trip on JDK 25. Run the developer guide Hunspell example on JDK 25.

With the test classes and runtime path from the extraction check, run this
probe from the root. Expect `40000` and `LIMIT`. It verifies a streaming digest
over more than 39 MiB and rejection of an oversized repeated selection.

```sh
java -Xmx32m -cp "$dir/test-classes:$dir/classes:$(cat "$dir/cp.txt")" eu.ideya.lingua.bg.interchange.ProfileHeapCheck
```

### CoNLL-U heap check

Run from the root on JDK 25. The probe generates over 39 MiB of annotated
sentences, projects each first FORM and checks the decoded, completed and
accepted counts and the output SHA-256 against incremental expectations.
Expect `40000` with a 32 MiB heap.

```sh
mvn -f lingua-bg-interchange/pom.xml test-compile dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=target/cp.txt
dir=lingua-bg-interchange/target
java -Xmx32m -cp "$dir/test-classes:$dir/classes:$(cat "$dir/cp.txt")" eu.ideya.lingua.bg.interchange.ConlluHeapCheck
```

### Hunspell heap check

Run from the root on JDK 25. With a 32 MiB heap, generate over 39 MiB per
role, filter one line per file and compare the profile totals and output digest
with incremental expectations. Expect `dic 40000` and `aff 40000`.

```sh
mvn -f lingua-bg-interchange/pom.xml test-compile dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=target/cp.txt
dir=lingua-bg-interchange/target
java -Xmx32m -cp "$dir/test-classes:$dir/classes:$(cat "$dir/cp.txt")" eu.ideya.lingua.bg.interchange.HunspellHeapCheck
```

### XML heap check

On JDK 25 from the root, run two extractions concurrently with a shared
32 MiB heap. One immutable profile selects 50000 entries in a generated
document over 40 MiB containing 500000 uniquely named skipped siblings.
Both runs verify counts and an incremental SHA-256. Expect two lines of
`50000`. Repeat this check on every XML parser upgrade.

```sh
mvn -f lingua-bg-interchange/pom.xml test-compile dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=target/cp.txt
dir=lingua-bg-interchange/target
java -Xmx32m -cp "$dir/test-classes:$dir/classes:$(cat "$dir/cp.txt")" eu.ideya.lingua.bg.interchange.XmlHeapCheck
```

### Checking compiler settings

Use `javap -verbose` on each module's target/classes/module-info.class and production classes to check major versions. In a disposable copy, confirm that calling `java.util.stream.Stream.of(1).toList()` in Core production code fails compilation, then remove that call. In each project add a temporary record with a main method under src/test/java in the module's exported package. Run `mvn clean package` there, check the record under target/test-classes for major 69, run it with `java -ea -cp target/test-classes` and its fully qualified name, and confirm `jar tf` excludes it from the production JAR.

## Engineering and release boundaries

Follow local package names, PascalCase types, lowerCamelCase methods and adjacent indentation (often tabs). Keep Javadoc on caller-visible preconditions and sentinel values. Review overload argument order, exceptions, console output and resource ownership against [architecture](ARCHITECTURE.md). Avoid broad formatting changes. Keep tests in the module’s src/test/java and fixtures in src/test/resources. Core needs no external dictionary or BGLangTools checkout.

VERIFIED — The Core and Audit POMs declare a site and a sonatype-repo profile with ossrh snapshot and release destinations. The commented deploy sequence includes source:jar and javadoc:jar. Javadoc references a missing src/main/java/overview.html and SCM URLs mention master despite main. UNKNOWN — publication availability, credentials, signing, release versioning and tagging policy. For release preparation verify all three JARs, inspect source and Javadoc artifacts, and confirm the destination and procedure with maintainers before any deployment. No release or publication verified.

## OpenSpec workflow

Use the [official installation guide](https://openspec.dev/docs/installation) and check `openspec --version`. This setup used 2.4.2. The CLI is developer tooling outside Maven. [Project scope](https://openspec.dev/docs/setup) was selected with `openspec init --scope project --tools codex --profile core`. Skills live in .agents/skills. Review generated differences after `openspec update` when upgrading. A normal checkout already has project instructions. Restart the agent to rediscover skills.

1. Read [AGENTS.md](AGENTS.md), trace the request through the code and [architecture](ARCHITECTURE.md), run `openspec list` and `openspec list --specs`. Use $openspec-explore for unresolved alternatives.
2. Use $openspec-propose for real changes. Review proposal scope and affected capabilities, observable spec deltas, design trade-offs and checkable tasks. Use $openspec-update-change if scope shifts. Check `openspec status --change <name>` and `openspec validate <name> --strict`.
3. Use $openspec-apply-change, run module checks and exercise the scenarios. Reconcile results, docs and deltas. Review the diff before syncing. Use $openspec-sync-specs if syncing separately, otherwise review the sync during $openspec-archive-change. Confirm completed tasks, then run `openspec validate --all --strict` and `openspec doctor`.
4. The two baselines cover the ordered dictionary's public lookup behavior and the only runnable audit. Specify further capabilities when touched, including grammar conversion, stress, persistence, search and registry extensions. Preserve the pre-change behavior in scenarios where compatibility matters. Keep structural history in architecture and intended changes in openspec/changes until archived.

### RDF streaming check

Run the [RDF round trip](lingua-bg-interchange/DEVELOPER_GUIDE.md#round-trip-rdf-statements)
and the [Bulgarian profile](lingua-bg-interchange/README.md#rdf-profiles)
on JDK 25. Check both launch paths with and without `--records`.

From the root, run the following probe with a 32 MiB heap. It streams
500000 statements per syntax, each with a distinct blank label, predicate
and datatype. Each input is 39166670 bytes. The probe checks the count and
compares the output SHA-256 with independently generated lines as it goes.

```sh
mvn -f lingua-bg-interchange/pom.xml test-compile dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=target/cp.txt
dir=lingua-bg-interchange/target
java -Xmx32m -cp "$dir/test-classes:$dir/classes:$(cat "$dir/cp.txt")" \
  eu.ideya.lingua.bg.interchange.RdfHeapCheck
```

### Offline Audit verification

Run the [collection example](lingua-bg-audit/README.md#offline-collections)
on both packaged launch paths. Compare inventories byte for byte and check
the configuration vectors and software hashes in report.jsonl against the
generated runtime path. Check for one Log4j SLF4J provider. Expect distinct
attempt IDs, a failed replay after changing the word list and a failed
Java recheck after changing the report. Keep each destination outside its
input tree. The Python generator is optional for Maven tests, which build
their own fixtures.

### Audit stress heap check

After Audit verification on JDK 25 run from the root. The probe generates
100000 distinct Bulgarian forms (over 32 MiB), marks every fourth and checks
all counters for plain and ZIP input. Expect two lines of `25000/100000`.

```sh
dir=lingua-bg-audit/target
java -Xmx32m -cp "$dir/test-classes:$dir/classes:$(cat "$dir/runtime-path.txt")" \
  eu.ideya.lingua.bg.audit.StressHeapCheck
```

Run the [A3 Java and CLI examples](lingua-bg-audit/README.md#run-the-stress-audit)
against the packaged JAR on both launch paths. Compare the direct and
reviewed JSON lines exactly and check the Java fractions 5/6, 3/5 and 8/11.
Use the separate `--forms` fixture. Review layout and phrase counts before
stress exclusions, then shape. Repeat the offline and Turtle checks above.
The default Turtle run on `lingua-bg-audit/src/test/resources/words.ttl`
must still show only rdf.labels and `bg: 5`.

### Audit comparison checks

Run the [A4 examples](lingua-bg-audit/README.md#run-a-comparison) with JDK 25
on the classpath and module path. Generate a fresh pair with `--compare`.
Compare the direct and reviewed summaries and repeat with `--from B`.
Check four JSON Lines decisions from A and three from B, both планина́ links,
the two missing-only files and the completion receipts. Confirm A3-only
permissions fail with PERMISSION_DENIED. Repeat the stress heap, offline
verification and Turtle checks with the regenerated runtime path.

### Audit projection heap check

After standalone Audit verification, run from the repository root on JDK 25.
The probe reads the synthetic review template from the Audit module. It
generates TSV and XML files each over 39 MiB and counts both concurrently
with a shared 32 MiB heap. It checks every counter against the generation
pattern, including one TSV header and two strings per XML entry. Expect
`10000/40000` and `50000/80000` in order.

```sh
(cd lingua-bg-audit && java -Xmx32m \
  -cp "target/test-classes:target/classes:$(cat target/runtime-path.txt)" \
  eu.ideya.lingua.bg.audit.ProjectionHeapCheck)
```

Run the [reviewed example](lingua-bg-audit/README.md#reviewed-tsv-and-xml-example)
on both launch paths. Compare the 3/4 summary and the two directions of
findings, including XML subrecords 1 and 2. Repeat the stress heap check.

### Audit lexical feature heap check

After Audit verification on JDK 25 run from the root. The probe generates
over 39 MiB each of TSV and XML, checks extraction progress, parent and
stress totals, then prints form occurrences and exact spelling counts.
Expect `tsv 40000 2` and `xml 80000 3` on separate lines.

```sh
(cd lingua-bg-audit && java -Xmx32m \
  -cp "target/test-classes:target/classes:$(cat target/runtime-path.txt)" \
  eu.ideya.lingua.bg.audit.FeatureHeapCheck)
```

### Audit inventory checks

Run the [inventory examples](lingua-bg-audit/README.md#lexical-inventory-comparison)
on both launch paths. Compare aggregate and example output separately and
confirm refusal with the forms fixture. After Audit verification run the
following probe on JDK 25. It reads over 39 MiB of repeated padded TSV
spellings with examples enabled. Expect `40000 2` under a 32 MiB heap.

```sh
(cd lingua-bg-audit && java -Xmx32m \
  -cp "target/test-classes:target/classes:$(cat target/runtime-path.txt)" \
  eu.ideya.lingua.bg.audit.InventoryHeapCheck)
```
