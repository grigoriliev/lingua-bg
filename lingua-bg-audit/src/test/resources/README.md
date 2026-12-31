# Audit characterization fixtures

Run `mvn -pl lingua-bg-audit -am test` from the repository root with JDK 25.
The caller sources compile with and without their module descriptor. The tests
launch fresh JVMs with Maven's runtime dependencies and capture stdout, stderr
and status separately. The CLI calls System.exit.

* [words.ttl](words.ttl) copies the [roadmap example](../../../../ROADMAP.md).
  Preserve the combining accents and the repeated mountain label. Jena stores
  five distinct triples, so the sole metric is `bg: 5`. Equal labels on two
  different subjects count twice.
* [multilingual.ttl](multilingual.ttl) adds a Bulgarian comment to the
  [smoke example](../../../../DEVELOPMENT.md#smoke-checks). Expect exactly
  the following stdout, including a final newline.

```text
Audit: rdf.labels

: 1
bg: 2
en: 1
```

AuditCliTest generates the remaining inputs in temporary directories. Empty
graphs print only the heading and blank line. The case variants of "x" collapse,
giving `bg: 2` and `en-US: 1` with the other labels. The implicit base for
`<thing>` is the child working directory even for a file in a subdirectory.

## Reviewing changes

Legacy behavior includes repeated reports, `Unknown audit: Optional.empty`
and success for missing input or an unknown selection alone. A selected run
accepts `ttl` and `ttl/` prefixes. Missing format and the advertised `freedict`
exit 3. Missing files, invalid Turtle, IRI labels and unknown options exit 1.
Check failure categories and absence of a report. Parser logs can vary.

Before updating expectations, repeat the packaged smoke checks on both paths
and compare channels, line endings and status. Review the RDF label spec and
script compatibility. Propose any intentional correction in its own OpenSpec
change, including changes to advertised inputs or diagnostics.
