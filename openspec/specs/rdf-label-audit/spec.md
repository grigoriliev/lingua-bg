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
