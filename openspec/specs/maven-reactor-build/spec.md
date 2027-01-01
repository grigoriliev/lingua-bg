# maven-reactor-build Specification

## Purpose

Define how developers build Core and Audit together while retaining independent module builds and publication.

## Characterization baseline (2026-12-26)

At commit `644b124`, the JDK 17 Maven reactor ran 30 Core cases with zero failures, errors or skips. The count describes this baseline and can grow as coverage expands. Audit had an empty test phase and separate CLI smoke checks.

| Core suite | Cases |
| --- | ---: |
| DictionaryTest | 5 |
| GrammarTest | 9 |
| GrammarResourceTest | 4 |
| PersistenceTest | 7 |
| KnownDefectTest | 5 |

The five [known-defect cases](../../../DEVELOPMENT.md#core-characterization-tests) run by default. A passing case reproduces a limitation. Review any changed observation when fixing the underlying behavior. The remaining cases cover contracts and observed behavior.

Standalone Core, selected Core and full reactor verification passed. An offline Core run with cached dependencies and no sibling checkout also passed. In a disposable copy, zero discovered tests and a deliberately failing assertion each failed the Core build.

## Requirements

### Requirement: Repository reactor
The repository SHALL build the selected modules on JDK 25 using matching reactor dependencies and preserve the java-compatibility requirements.

#### Scenario: Full build without installed Core
- **WHEN** a developer runs `mvn clean verify` at the root with compatible Simplicity and other external dependencies available but neither Core nor Interchange installed
- **THEN** Maven builds Core and Interchange before Audit and produces Core, Audit and Interchange JARs without installing Core or Interchange

#### Scenario: Audit with prerequisites
- **WHEN** a developer runs `mvn -pl lingua-bg-audit -am clean verify` with outdated local Core and Interchange snapshots of the same versions
- **THEN** Audit uses both Core and Interchange built from this checkout

#### Scenario: Core alone
- **WHEN** a developer runs `mvn -pl lingua-bg-core clean verify`
- **THEN** Maven verifies Core without building Audit or Interchange

#### Scenario: Interchange alone
- **WHEN** a developer runs `mvn -pl lingua-bg-interchange -am clean verify` with its external dependencies available
- **THEN** Maven verifies Interchange without building or resolving Core or Audit

### Requirement: Independent modules
All three module POMs SHALL remain buildable without resolving the aggregator as a parent.

#### Scenario: Separate builds
- **WHEN** a developer installs Core and Interchange through their own POMs and verifies Audit through its own POM with external dependencies available
- **THEN** all three builds succeed without an installed aggregator

#### Scenario: Standalone Interchange
- **WHEN** a developer runs `mvn -f lingua-bg-interchange/pom.xml clean verify` with its external dependencies available
- **THEN** verification succeeds without installed aggregator, Core, Audit or Simplicity artifacts

### Requirement: Aggregator deployment exclusion
The root project SHALL explicitly skip Maven deployment while allowing local installation and preserving module deployment.

#### Scenario: Local installation
- **WHEN** a developer runs `mvn install` from the root
- **THEN** Maven installs the aggregator POM and all three modules locally

#### Scenario: Reactor deployment
- **WHEN** the reactor runs deploy against an empty writable alternate file repository
- **THEN** all three module JARs and their POMs appear there and no aggregator artifact appears

### Requirement: Core regression checks
The default Core test phase SHALL run dictionary lookup and ordering, grammatical encoding and persistence checks and report known-defect cases separately from contract cases.

#### Scenario: Reactor and standalone verification
- **WHEN** a contributor runs root verification or standalone Core verification on JDK 25 with dependencies available
- **THEN** Core reports executed tests for each area including separately identifiable known-defect cases
- **AND** a failing assertion fails verification

#### Scenario: Self-contained downstream examples
- **GIVEN** normal build dependencies are available without a BGLangTools checkout or external dictionary files
- **WHEN** Core tests run
- **THEN** generated-form ordering, ambiguous text round trips and BTB resource checks execute using only project fixtures or in-memory inputs

#### Scenario: Missing tests
- **WHEN** the default Core test phase discovers zero tests
- **THEN** the build fails

### Requirement: Shared Maven plugin versions
Core, Audit and Interchange SHALL declare matching stable versions of the Compiler, Enforcer, Javadoc and Site plugins in their independent POMs.

#### Scenario: Compare standalone builds
- **WHEN** a developer resolves the three module POMs independently with Maven 3.9.9 on JDK 25
- **THEN** each shared plugin resolves to the same version in all three modules
- **AND** compilation still targets Java 11 for Core and Java 25 for Audit and Interchange

### Requirement: Interchange regression checks
The default Interchange test phase SHALL run self-contained checks of record transfer, registry behavior and CLI discovery and fail if tests fail or none run.

#### Scenario: Self-contained verification
- **WHEN** a developer verifies Interchange alone or through the full reactor without external linguistic resources
- **THEN** the suite exercises all three areas using synthetic data

#### Scenario: Missing or failing tests
- **WHEN** the default Interchange test phase discovers zero tests or an assertion fails
- **THEN** Maven fails verification

### Requirement: Audit regression checks
The default Audit test phase SHALL run self-contained checks of exported Java contracts, local source verification, stress coverage and local Turtle CLI behavior on JDK 25. Verification SHALL fail on a failed assertion or zero discovered Audit tests.

#### Scenario: Standalone and reactor coverage
- **GIVEN** normal build prerequisites and no external linguistic data
- **WHEN** a contributor verifies Audit alone with freshly installed Core and Interchange, selects Audit with prerequisites or verifies the full reactor
- **THEN** Audit reports executed Java caller and CLI tests exercising both classpath and named-module launches
- **AND** the production Audit JAR excludes test classes and fixtures

#### Scenario: Missing tests
- **WHEN** no Audit tests are discovered even though Core tests pass
- **THEN** the selected reactor build fails in Audit

#### Scenario: Failing assertion
- **WHEN** an Audit assertion fails in standalone verification
- **THEN** Maven fails verification

#### Scenario: Stress coverage from matching modules
- **WHEN** standalone or reactor Audit verification runs with matching Core and Interchange on JDK 25
- **THEN** external Java callers and CLI tests exercise direct and reviewed stress counts on the classpath and module path
- **AND** Audit requires Core and Interchange without re-exporting either dependency or adding exported packages
- **AND** a named caller requiring only Audit can count marked forms
