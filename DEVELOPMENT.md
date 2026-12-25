# Development and verification

## Build from the repository root

VERIFIED — [Core](lingua-bg-core/pom.xml) and [Audit](lingua-bg-audit/pom.xml) are separate Maven projects under eu.ideya.lingua.bg at 0.1.0-SNAPSHOT. No parent reactor, wrapper or submodules. Each uses src/main/java including module-info.java. Only Core has src/main/resources. No tracked tests, generated sources, CI scripts or example datasets at c3c7330.

| Component | Configured source / target | Compiler plugin | Javadoc / Site |
| --- | --- | --- | --- |
| Core | 11 / 11 | 3.13.0 | 3.5.0 / 3.12.1 |
| Audit | 16 / 16 | 3.14.1 | 3.12.0 / 3.21.0 |

VERIFIED — Use a full JDK with both targets. The POMs set UTF-8 and source/target, without --release. Newer platform APIs can compile accidentally. Jena Core 5.6.0 contains Java 17 bytecode (major 61), so Java 16 alone cannot run the auditor. Java 11 and 16 describe project class files (55 and 60). UNKNOWN — exact minimum supported JDKs and Maven versions. The onboarding run used Maven 3.9.9 on Linux with JetBrains Runtime JDK 25.0.5.1. The default Java 21 installation here lacked javac and ct.sym.

Resolve eu.ideya:simplicity:0.1.0-SNAPSHOT first. The example uses an existing sibling checkout (verified at 4ee8512). Skip its install if your local repository already contains the compatible snapshot. Maven needs repository access for uncached plugins and dependencies.

```sh
java -version
javac -version
mvn -version
mvn -f ../simplicity/pom.xml install
mvn -f lingua-bg-core/pom.xml install
mvn -f lingua-bg-audit/pom.xml verify
```

Install Core again after changes so Audit sees the new JAR. Use `mvn -f lingua-bg-core/pom.xml test` or `mvn -f lingua-bg-audit/pom.xml test` for the individual test phase. Both full builds already run it. No test profiles, external test services, required application environment variables, coverage gate or configured static analysis. Enforcer 3.2.1 is declared without a bound rule execution. Mutable snapshots and lifecycle defaults limit reproducibility. Build output goes in each target/ and can appear as untracked files.

## Smoke checks

VERIFIED — The following POSIX examples use a classpath. For changes to exports or dependencies, also check named module compilation and downstream access. Run from the root after the builds.

```sh
mvn -f lingua-bg-audit/pom.xml dependency:build-classpath -Dmdep.outputFile=target/cp.txt
cp_file=lingua-bg-audit/target/cp.txt
cat > lingua-bg-audit/target/sample.ttl <<'TTL'
@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
<urn:book> rdfs:label "книга"@bg, "book"@en, "plain" .
<urn:two> rdfs:label "две"@bg .
TTL
java -cp "lingua-bg-audit/target/classes:$(cat "$cp_file")" \
  eu.ideya.lingua.bg.audit.LinguaBGAudit -i lingua-bg-audit/target/sample.ttl -f ttl
```

Expect `Audit: rdf.labels`, then an empty language key with count 1, bg with 2 and en with 1. Repeat with -f freedict for status 3. An unknown audit alone can return 0 without reading input. Check actual metrics as well as status.

For a Core client, save this example as lingua-bg-core/target/Check.java and run `java -ea -cp "lingua-bg-core/target/classes:$(cat lingua-bg-audit/target/cp.txt)" lingua-bg-core/target/Check.java` after generating the classpath above.

```java
import eu.ideya.lingua.bg.core.*;

class Check {
    public static void main(String[] args) throws Exception {
        BgDictionary d = new BgDictionary();
        int singular = BTBUtils.getGrammLabelUid("Ncfs");
        WordEntry lemma = d.addWord("книга", singular, -1);
        d.addWord("книги", BTBUtils.getGrammLabelUid("Ncfp"), lemma.id);
        assert d.findLemmas("книги")[0] == lemma;
        assert d.getLemmas("книги").length == 0;
        assert d.addWord("книга", singular, -1) == null;
        assert d.getTokenCount() == 2;
    }
}
```

Duplicate diagnostics are expected. Successful assertions produce no summary. These checks supplement Maven's empty test phases.

## Engineering and release boundaries

Follow local package names, PascalCase types, lowerCamelCase methods and adjacent indentation (often tabs). Keep Javadoc on caller-visible preconditions and sentinel values. Review overload argument order, exceptions, console output and resource ownership against [architecture](ARCHITECTURE.md). Avoid broad formatting changes. For future tests, use the module's src/test/java and explicitly decide any test dependency in the proposal.

VERIFIED — Both POMs declare a site and a sonatype-repo profile with ossrh snapshot and release destinations. The commented deploy sequence includes source:jar and javadoc:jar. Javadoc references a missing src/main/java/overview.html and SCM URLs mention master despite main. UNKNOWN — publication availability, credentials, signing, release versioning and tagging policy. For release preparation verify both JARs, inspect source and Javadoc artifacts, and confirm the destination and procedure with maintainers before any deployment. No release or publication verified.

## OpenSpec workflow

Use the [official installation guide](https://openspec.dev/docs/installation) and check `openspec --version`. This setup used 2.4.2. The CLI is developer tooling outside Maven. [Project scope](https://openspec.dev/docs/setup) was selected with `openspec init --scope project --tools codex --profile core`. Skills live in .agents/skills. Review generated differences after `openspec update` when upgrading. A normal checkout already has project instructions. Restart the agent to rediscover skills.

1. Read [AGENTS.md](AGENTS.md), trace the request through the code and [architecture](ARCHITECTURE.md), run `openspec list` and `openspec list --specs`. Use $openspec-explore for unresolved alternatives.
2. Use $openspec-propose for real changes. Review proposal scope and affected capabilities, observable spec deltas, design trade-offs and checkable tasks. Use $openspec-update-change if scope shifts. Check `openspec status --change <name>` and `openspec validate <name> --strict`.
3. Use $openspec-apply-change, run module checks and exercise the scenarios. Reconcile results, docs and deltas. Review the diff before syncing. Use $openspec-sync-specs if syncing separately, otherwise review the sync during $openspec-archive-change. Confirm completed tasks, then run `openspec validate --all --strict` and `openspec doctor`.
4. The two baselines cover the ordered dictionary's public lookup behavior and the only runnable audit. Specify further capabilities when touched, including grammar conversion, stress, persistence, search and registry extensions. Preserve the pre-change behavior in scenarios where compatibility matters. Keep structural history in architecture and intended changes in openspec/changes until archived.
