# Resource interchange

## MODIFIED Requirements

### Requirement: Command-line discovery
The `LinguaBGInterchange` entry point SHALL support `--help`, `formats`, `inspect`, `list` and `extract`. Successful commands SHALL exit with status 0 and leave standard error empty. The packaged CLI SHALL use the same built-in record registry as Java clients.

#### Scenario: Help
- **WHEN** the user supplies only `--help`
- **THEN** standard output describes usage, record format discovery, container inspection, listing, member selection, limits and profile-driven extraction without advertising general conversion
- **AND** help shows `extract --profile PROFILE --input INPUT --output DATA --report REPORT [--records]`
- **AND** help names the five packaged formats

#### Scenario: Empty installation
- **WHEN** a caller runs `formats` with an explicitly supplied empty registry
- **THEN** standard output is empty and no compression or archive types appear

#### Scenario: Packaged formats
- **WHEN** the user runs `formats` with the packaged registry
- **THEN** standard output contains exactly five newline-terminated lines in order, `csv read,write`, `json read,write`, `jsonl read,write`, `text read,write` and `tsv read,write`
- **AND** no compression or archive types appear

#### Scenario: Listing registered capabilities
- **WHEN** the command runs against a test registry with a writer for `zeta`, a reader for `beta` and both directions for `alpha`
- **THEN** standard output contains three lines in order, `alpha read,write`, `beta read` and `zeta write`, each terminated by a newline

#### Scenario: Invalid invocation
- **WHEN** the user provides no arguments, an unknown option or command, or extra operands outside the command grammar
- **THEN** the process exits with status 2, leaves standard output empty and prints a usage diagnostic without a stack trace to standard error
