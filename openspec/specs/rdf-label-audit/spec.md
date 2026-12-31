# RDF label audit

## Purpose

Describe selection and language counts for the command-line audit of local Turtle data.

## Requirements

### Requirement: Audit selection
For a supplied input path the command SHALL default to rdf.labels when no audit list is given. It SHALL select exact IDs from a comma-separated list, report unknown selections on standard error and skip them.

#### Scenario: Mixed selection
- **GIVEN** a valid local Turtle file with literal labels and format ttl
- **WHEN** the selection is UNKNOWN,rdf.labels
- **THEN** the command reports an unknown audit and runs rdf.labels once

#### Scenario: No selected audit exists
- **WHEN** the command receives an absent file path and only an unknown audit ID
- **THEN** it reports an unknown audit, emits no metrics and exits successfully without opening the file

### Requirement: Input handling
A selected RDF audit SHALL read a local file as Turtle for format ttl or a value beginning with ttl/. A missing or unsupported format for that run SHALL produce an error and exit status 3.

#### Scenario: Missing format
- **WHEN** the command receives only an input file option
- **THEN** standard error includes "Unknown format" and the exit status is 3

#### Scenario: Unsupported format
- **WHEN** a local path and format freedict are supplied without an audit list
- **THEN** the exit status is 3 and no metrics are printed

#### Scenario: Missing path
- **WHEN** the only options are -f ttl
- **THEN** the command reports missing input, displays help and exits with status 0

### Requirement: Language counts
The audit SHALL count rdfs:label statements by literal language, use an empty key for untagged literals and ignore other predicates. It SHALL print the audit heading followed by key and count lines in ascending key order without a separate total.

#### Scenario: Several languages
- **GIVEN** a graph with two bg labels, one en label, one untagged label and a bg comment
- **WHEN** the default audit runs with format ttl
- **THEN** the heading is "Audit: rdf.labels"
- **AND** the metric lines are ": 1", "bg: 2" and "en: 1" in that order

#### Scenario: Empty graph
- **WHEN** the default audit runs on an empty Turtle file with format ttl/x
- **THEN** it prints the heading without metric lines

#### Scenario: Nonliteral label
- **GIVEN** an rdfs:label statement whose object is an IRI
- **WHEN** the label audit runs
- **THEN** the command fails on literal conversion without printing a successful label report

### Requirement: Exported Audit caller behavior
Classpath and named-module callers SHALL be able to supply typed audits and a registry through the public Audit package. Registry defaults SHALL preserve encounter order, filter by category and return the first exact ID match.

#### Scenario: Caller-defined registry
- **GIVEN** a registry returning a METRIC named `x`, a LINT named `y` and another METRIC named `x`
- **WHEN** a caller streams all entries, filters by METRIC and looks up IDs
- **THEN** the stream contains all three in order and the filter returns the first and third in order
- **AND** lookup of `x` returns the first instance while `X` and ` x` return empty

#### Scenario: Caller-supplied metrics
- **WHEN** an `Audit<String>` returns an `AuditResult` constructed from a mutable metrics map for its input
- **THEN** the caller can read its ID name, category and description and obtain the same map through `getMetrics()`
- **AND** later changes to the supplied map are visible through the result

### Requirement: Local Turtle graph identity
The existing command SHALL count distinct label triples after Turtle resolution on both launch paths. Different subjects remain distinct even with identical literal objects.

#### Scenario: Repeated assertion
- **GIVEN** five subjects with one Bulgarian label each and an exact repetition of the fifth triple in the six-label roadmap fixture
- **WHEN** the default audit runs with `ttl`
- **THEN** status is 0 and stdout consists of `Audit: rdf.labels`, a blank line and `bg: 5`, each line terminated

#### Scenario: Same text on different subjects
- **WHEN** two different subjects each have the label `"книга"@bg`
- **THEN** the only metric is `bg: 2`

#### Scenario: Tag case
- **WHEN** one subject has labels `"x"@BG`, `"x"@bg`, `"y"@Bg` and `"z"@EN-us`
- **THEN** the only metric lines in order are `bg: 2` and `en-US: 1`

#### Scenario: Implicit base
- **GIVEN** a Turtle file in a subdirectory of the working directory without a base declaration
- **WHEN** the same label is asserted on `<thing>` and the absolute file IRI of `thing` in the working directory
- **THEN** the two assertions contribute one label

### Requirement: Legacy command outcomes
The classpath and named-module commands SHALL preserve the current application output channels, report framing and exit statuses for legacy selections and errors.

#### Scenario: Repeated and unknown selections
- **WHEN** a valid empty file is supplied with `-f ttl/ -a UNKNOWN,rdf.labels,rdf.labels`
- **THEN** stderr reports `Unknown audit: Optional.empty` once and status is 0
- **AND** stdout contains two copies of the heading each followed by a blank line, with no metrics

#### Scenario: No input option
- **WHEN** the caller supplies only `-f ttl`
- **THEN** stderr contains `Missing input. Specify file, directory, or URL`, stdout includes usage and the command exits 0

#### Scenario: Failed selected run
- **WHEN** a selected Turtle run encounters an absent file, malformed Turtle or an IRI label object
- **THEN** the process exits 1 with a failure on stderr and no audit heading or metrics

#### Scenario: Unknown option
- **WHEN** the caller supplies `--bogus`
- **THEN** the process exits 1 with an option error on stderr and no audit report
