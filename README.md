# Lingua-BG
A Java library designed to represent and manage linguistic data for the Bulgarian language.

Use [Core](lingua-bg-core/README.md) to encode Bulgarian morphology, group inflected forms under lemmas, search dictionaries and exchange linguistic data. Use [Audit](lingua-bg-audit/README.md) to [count stress on Bulgarian forms](lingua-bg-audit/README.md#stress-coverage), inspect source declarations, [verify offline collections](lingua-bg-audit/README.md#offline-collections), check reviewed uses, collect restricted lemma inventories and count RDF labels by language in a local Turtle file. Use [Interchange](lingua-bg-interchange/README.md) to inspect local files, list nested ZIP and TAR payloads, decode GZip, BZip2 and XZ, stream UTF-8 text, CSV, TSV, CoNLL-U, Hunspell dictionaries and affix files, XML, JSON, JSON Lines and [RDF statements](lingua-bg-interchange/README.md#rdf-statements), and register your own readers and writers. **CLI compatibility** — Interchange `formats` now lists `conllu`, `csv`, `hunspell-aff`, `hunspell-dic`, `json`, `jsonl`, `nq`, `nt`, `text`, `tsv`, `ttl` and `xml`. Update scripts expecting nine lines or the previous help text. Regenerate the Maven runtime path to include RDF4J Rio 6.1.0, SLF4J and their dependencies. Supply your own data. This repository ships neither a dictionary corpus nor a hosted service.

Use JDK 25 for development and testing. Core supports Java 11 and later. Audit and Interchange require Java 25 or later.

Install the compatible Simplicity snapshot, then run `mvn clean verify` at the repository root to build all three modules. To build Interchange alone without Simplicity, run `mvn -f lingua-bg-interchange/pom.xml clean verify`. Start with the [build and smoke checks](DEVELOPMENT.md).

- [Architecture and history](ARCHITECTURE.md) explains the module split, exported APIs, formats and known limits.
- [Bulgarian stress](lingua-bg-core/README.md#bulgarian-stress) shows how to compare spellings and read marked vowel positions in Java 11.
- [Module roadmap](ROADMAP.md) tracks stress coverage, archive comparisons and dictionary gap reviews.
- [Interchange developer guide](lingua-bg-interchange/DEVELOPER_GUIDE.md) shows how to stream, filter and write records in Java.
- [Lexical inventory comparison](lingua-bg-audit/README.md#run-an-inventory-comparison) measures exact and normalized overlap, source additions and family coverage across reviewed Bulgarian inputs.
- [Lexical feature coverage](lingua-bg-audit/README.md#lexical-feature-coverage) counts analyses, entries, forms, exact spellings and supplied annotations in reviewed TSV and XML.
- [Resource profiles](lingua-bg-interchange/README.md#resource-profiles) project selected fields to JSON Lines from Java or the local `extract` command. Help and usage now include this command.
- [Extraction provenance](lingua-bg-interchange/README.md#extraction-provenance) shows how Java callers can trace selected payloads and output ranges in a separate JSON Lines report.
- [Dictionary lookup](openspec/specs/dictionary-lookup/spec.md) and [RDF label auditing](openspec/specs/rdf-label-audit/spec.md) describe selected observable behavior.
- [Agent instructions](AGENTS.md) cover the OpenSpec workflow for future changes.

## Verify an offline collection

Standalone Audit builds now require matching Core and Interchange installations.
Regenerate the runtime path after upgrading. After the root build, run this
synthetic example on JDK 25 with Python 3.

```sh
work=$(mktemp -d)
python3 lingua-bg-audit/example.py "$work/tree"
dir=lingua-bg-audit/target
java -cp "$dir/lingua-bg-audit-0.1.0-SNAPSHOT.jar:$(cat "$dir/runtime-path.txt")" \
  eu.ideya.lingua.bg.audit.LinguaBGAudit source verify \
  --collection "$work/tree/collection.json" --root "$work/tree" --run "$work/run"
```

Expect `VERIFIED`. Changing words.txt and repeating with a fresh run directory
yields `DIGEST_MISMATCH` and status 1. See the [module-path example and
failure checks](lingua-bg-audit/README.md#verify-a-snapshot).

## Count stress on local forms

After the root build, use JDK 25 and Python 3 to try the leading `stress`
command. The example counts duplicates and excludes the dictionary header.

```sh
work=$(mktemp -d)
python3 lingua-bg-audit/example.py "$work/forms" --forms
dir=lingua-bg-audit/target
path="$dir/lingua-bg-audit-0.1.0-SNAPSHOT.jar:$(cat "$dir/runtime-path.txt")"
main=eu.ideya.lingua.bg.audit.LinguaBGAudit
java -cp "$path" "$main" stress --input "$work/forms/B.zip" --format hunspell-dic --member bg.dic
java -cp "$path" "$main" stress --collection "$work/forms/collection.json" --root "$work/forms"
```

Expect coverage `"3/5"` and `"8/11"`. See [Audit](lingua-bg-audit/README.md#stress-coverage)
for permissions, exclusions, exact output and the Java API.

## Compare stressed forms

Use [Audit comparison](lingua-bg-audit/README.md#run-a-comparison) to check
marked spellings against a second local file or reviewed collection. The
`compare` command and `StressComparison` Java API return directional counts.
Request JSON Lines for traceable decisions or TSV for missing spellings.
Reviewed collections also accept a single TSV column or repeated XML texts.
Try the [reviewed example](lingua-bg-audit/README.md#reviewed-tsv-and-xml-example)
for a 3/4 count and a two-way comparison. Direct formats remain text and
Hunspell dictionaries. For the archive comparison, generate the synthetic inputs with `example.py DIR --compare`.

## Commit messages

Use [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/)
for new commits. Write a short, imperative summary in the form
`type(scope): description`. The scope names the affected area. If no scope
fits, omit the parentheses, as in `chore: clean up project files`.

| Change | Example |
| --- | --- |
| New feature | `feat(i18n): add locale fallback support` |
| Bug fix | `fix(stream): preserve iterator encounter order` |
| Documentation | `docs(readme): document Maven setup` |
| Tests | `test(i18n): cover missing resource bundles` |
| Refactoring | `refactor(i18n): simplify bundle lookup` |
| Build or dependencies | `build(maven): update compiler plugin` |
| Maintenance | `chore(openspec): archive completed change` |
