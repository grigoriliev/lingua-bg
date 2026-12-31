# Resource interchange

## MODIFIED Requirements

### Requirement: Built-in record registry
The immutable combined registry SHALL expose typed keys for `ttl`, `nt`, `nq` (RdfStatement), `xml` (XmlElement), `hunspell-aff` (HunspellAffRecord), `hunspell-dic` (HunspellDicRecord), `conllu` (ConlluSentence), `text` (String), `csv` and `tsv` (DelimitedRow), and `json` and `jsonl` (JsonValue). Each SHALL support exact reader, iterable writer and session writer lookup. The text registry retains three formats. Custom builders start empty.

#### Scenario: Java lookup
- **WHEN** a named Java client resolves the twelve combined built-in keys
- **THEN** each key resolves a reader, a writer and a streaming writer and a lookup for `tsv` with String as the record class is empty

#### Scenario: Registry scope
- **WHEN** a caller compares the original text factory, the JSON factory, the CoNLL-U factory, the Hunspell factory, the XML factory, the RDF factory and the combined factory
- **THEN** their identifier sets are respectively `csv, text, tsv`, `json, jsonl`, `conllu`, `hunspell-aff, hunspell-dic`, `xml`, `nq, nt, ttl` and `conllu, csv, hunspell-aff, hunspell-dic, json, jsonl, nq, nt, text, tsv, ttl, xml`
- **AND** a streaming lookup for `json` using String as its record class is empty
- **AND** lookup of `conllu` with DelimitedRow returns no reader or writer
- **AND** lookup of either Hunspell identifier with the other role’s record class returns no reader, iterable writer or streaming writer
- **AND** lookup of `xml` with String instead of XmlElement returns no handler
- **AND** lookup of `ttl`, `nt` or `nq` with String instead of RdfStatement returns no handler

#### Scenario: Custom registry isolation
- **WHEN** a client creates an empty registry and then registers its own `text` handler on a fresh builder
- **THEN** the empty registry remains empty and neither custom registry changes the built-ins

### Requirement: Command-line discovery
The `LinguaBGInterchange` entry point SHALL support `--help`, `formats`, `inspect`, `list` and `extract`. Successful commands SHALL exit with status 0 and leave standard error empty. The packaged CLI SHALL use the same built-in record registry as Java clients.

#### Scenario: Help
- **WHEN** the user supplies only `--help`
- **THEN** standard output describes usage, record format discovery, container inspection, listing, member selection, limits and profile-driven extraction without advertising general conversion
- **AND** help shows `extract --profile PROFILE --input INPUT --output DATA --report REPORT [--records]`
- **AND** help names the twelve packaged formats including `conllu`, `hunspell-aff`, `hunspell-dic`, `xml`, `ttl`, `nt` and `nq`

#### Scenario: Empty installation
- **WHEN** a caller runs `formats` with an explicitly supplied empty registry
- **THEN** standard output is empty and no compression or archive types appear

#### Scenario: Packaged formats
- **WHEN** the user runs `formats` with the packaged registry
- **THEN** standard output contains exactly twelve newline-terminated lines in order, `conllu read,write`, `csv read,write`, `hunspell-aff read,write`, `hunspell-dic read,write`, `json read,write`, `jsonl read,write`, `nq read,write`, `nt read,write`, `text read,write`, `tsv read,write`, `ttl read,write` and `xml read,write`
- **AND** no compression or archive types appear

#### Scenario: Listing registered capabilities
- **WHEN** the command runs against a test registry with a writer for `zeta`, a reader for `beta` and both directions for `alpha`
- **THEN** standard output contains three lines in order, `alpha read,write`, `beta read` and `zeta write`, each terminated by a newline

#### Scenario: Invalid invocation
- **WHEN** the user provides no arguments, an unknown option or command, or extra operands outside the command grammar
- **THEN** the process exits with status 2, leaves standard output empty and prints a usage diagnostic without a stack trace to standard error

### Requirement: Optional streaming writer lookup
The Java registry SHALL expose typed lookup of writers that support output sessions using the same exact format identifier and record class as ordinary writer lookup. The existing writer registration SHALL accept both kinds of writer in the same slot. An iterable-only writer SHALL remain usable without being advertised as session capable.

#### Scenario: Existing writer lambda
- **WHEN** a client registers a two-argument iterable writer lambda
- **THEN** the ordinary lookup returns it, the streaming lookup is empty and neither lookup invokes the writer

#### Scenario: Session-capable writer
- **WHEN** a client registers a streaming writer through the existing writer registration
- **THEN** both lookups return the same writer for its exact typed key
- **AND** attempting to register another writer of either kind for that key still fails without changing the existing registration

#### Scenario: Missing support
- **WHEN** a streaming lookup requests an unknown identifier, a reader-only key or an existing identifier with a different record class
- **THEN** the result is empty without invoking any handler

#### Scenario: Discovery compatibility
- **WHEN** a client compares the built-in registry descriptors and the packaged `formats` listing after session support is enabled
- **THEN** CoNLL-U, CSV, Hunspell affix, Hunspell dictionary, JSON, JSON Lines, N-Quads, N-Triples, text, TSV, Turtle and XML advertise only read and write support in identifier order without a separate session direction or container entries
