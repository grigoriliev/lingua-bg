# Resource interchange

## ADDED Requirements

### Requirement: Built-in record registry
The exported Java API SHALL provide typed keys and an immutable registry with readers and writers for `text` (String) and `csv` and `tsv` (DelimitedRow). Custom registry builders SHALL continue to start empty. Built-ins SHALL obey the existing identifier, class and direction rules.

#### Scenario: Java lookup
- **WHEN** a named Java client resolves the three built-in keys
- **THEN** each key resolves both a reader and a writer and a lookup for `tsv` with String as the record class is empty

#### Scenario: Custom registry isolation
- **WHEN** a client creates an empty registry and then registers its own `text` handler on a fresh builder
- **THEN** the empty registry remains empty and neither custom registry changes the built-ins

## MODIFIED Requirements

### Requirement: Command-line discovery
The `LinguaBGInterchange` entry point SHALL support `--help`, `formats`, `inspect` and `list`. Successful commands SHALL exit with status 0 and leave standard error empty. The packaged CLI SHALL use the same built-in record registry as Java clients.

#### Scenario: Help
- **WHEN** the user supplies only `--help`
- **THEN** standard output describes usage, record format discovery, container inspection, listing, member selection and limits without advertising conversion or extraction
- **AND** help no longer claims there are no built-in record formats

#### Scenario: Empty installation
- **WHEN** a caller runs `formats` with an explicitly supplied empty registry
- **THEN** standard output is empty and no compression or archive types appear

#### Scenario: Packaged formats
- **WHEN** the user runs `formats` with the packaged registry
- **THEN** standard output contains exactly three newline-terminated lines in order, `csv read,write`, `text read,write` and `tsv read,write`
- **AND** no compression or archive types appear

#### Scenario: Listing registered capabilities
- **WHEN** the command runs against a test registry with a writer for `zeta`, a reader for `beta` and both directions for `alpha`
- **THEN** standard output contains three lines in order, `alpha read,write`, `beta read` and `zeta write`, each terminated by a newline

#### Scenario: Invalid invocation
- **WHEN** the user provides no arguments, an unknown option or command, or extra operands outside the command grammar
- **THEN** the process exits with status 2, leaves standard output empty and prints a usage diagnostic without a stack trace to standard error
