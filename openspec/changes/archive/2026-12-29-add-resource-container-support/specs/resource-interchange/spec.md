# Resource interchange

## MODIFIED Requirements

### Requirement: Command-line discovery
The `LinguaBGInterchange` entry point SHALL support `--help`, `formats`, `inspect` and `list`. Successful commands SHALL exit with status 0 and leave standard error empty. Container support SHALL leave the packaged record registry empty.

#### Scenario: Help
- **WHEN** the user supplies only `--help`
- **THEN** standard output describes usage, record format discovery, container inspection, listing, member selection and limits without advertising conversion or extraction

#### Scenario: Empty installation
- **WHEN** the user runs `formats` with the packaged registry after container support is added
- **THEN** standard output is empty and no compression or archive types appear

#### Scenario: Listing registered capabilities
- **WHEN** the command runs against a test registry with a writer for `zeta`, a reader for `beta` and both directions for `alpha`
- **THEN** standard output contains three lines in order, `alpha read,write`, `beta read` and `zeta write`, each terminated by a newline

#### Scenario: Invalid invocation
- **WHEN** the user provides no arguments, an unknown option or command, or extra operands outside the command grammar
- **THEN** the process exits with status 2, leaves standard output empty and prints a usage diagnostic without a stack trace to standard error
