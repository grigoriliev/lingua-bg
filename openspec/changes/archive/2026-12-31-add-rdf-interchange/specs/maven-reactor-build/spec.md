## MODIFIED Requirements

### Requirement: Repository reactor
The repository SHALL build the selected modules on JDK 25 using matching reactor dependencies and preserve the java-compatibility requirements.

#### Scenario: Full build without installed Core
- **WHEN** a developer runs `mvn clean verify` at the root with compatible Simplicity and other external dependencies available but no installed Core
- **THEN** Maven builds Core before Audit and produces Core, Audit and Interchange JARs without installing Core

#### Scenario: Audit with prerequisites
- **WHEN** a developer runs `mvn -pl lingua-bg-audit -am clean verify` with an outdated local Core snapshot of the same version
- **THEN** Audit uses the Core built from this checkout

#### Scenario: Core alone
- **WHEN** a developer runs `mvn -pl lingua-bg-core clean verify`
- **THEN** Maven verifies Core without building Audit or Interchange

#### Scenario: Interchange alone
- **WHEN** a developer runs `mvn -pl lingua-bg-interchange -am clean verify` with its external dependencies available
- **THEN** Maven verifies Interchange without building or resolving Core or Audit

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
