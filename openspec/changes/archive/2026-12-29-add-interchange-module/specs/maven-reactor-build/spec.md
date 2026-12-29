# Maven reactor build

## MODIFIED Requirements

### Requirement: Repository reactor
The repository SHALL build the selected modules on JDK 21 using matching reactor dependencies and preserve the java-compatibility requirements.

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

### Requirement: Independent modules
All three module POMs SHALL remain buildable without resolving the aggregator as a parent.

#### Scenario: Separate builds
- **WHEN** a developer installs Core through its own POM and verifies Audit through its own POM with external dependencies available
- **THEN** both builds succeed without an installed aggregator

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

### Requirement: Shared Maven plugin versions
Core, Audit and Interchange SHALL declare matching stable versions of the Compiler, Enforcer, Javadoc and Site plugins in their independent POMs.

#### Scenario: Compare standalone builds
- **WHEN** a developer resolves the three module POMs independently with Maven 3.9.9 on JDK 21
- **THEN** each shared plugin resolves to the same version in all three modules
- **AND** compilation still targets Java 11 for Core and Java 21 for Audit and Interchange

## ADDED Requirements

### Requirement: Interchange regression checks
The default Interchange test phase SHALL run self-contained checks of record transfer, registry behavior and CLI discovery and fail if tests fail or none run.

#### Scenario: Self-contained verification
- **WHEN** a developer verifies Interchange alone or through the full reactor without external linguistic resources
- **THEN** the suite exercises all three areas using synthetic data

#### Scenario: Missing or failing tests
- **WHEN** the default Interchange test phase discovers zero tests or an assertion fails
- **THEN** Maven fails verification
