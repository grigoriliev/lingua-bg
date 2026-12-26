# maven-reactor-build Specification

## Purpose

Define how developers build Core and Audit together while retaining independent module builds and publication.

## Requirements

### Requirement: Repository reactor
The repository SHALL build the selected modules on JDK 17 using matching reactor dependencies and preserve the java-compatibility requirements.

#### Scenario: Full build without installed Core
- **WHEN** a developer runs `mvn clean verify` at the root with compatible Simplicity and other external dependencies available but no installed Core
- **THEN** Maven builds Core before Audit and produces both JARs without installing Core

#### Scenario: Audit with prerequisites
- **WHEN** a developer runs `mvn -pl lingua-bg-audit -am clean verify` with an outdated local Core snapshot of the same version
- **THEN** Audit uses the Core built from this checkout

#### Scenario: Core alone
- **WHEN** a developer runs `mvn -pl lingua-bg-core clean verify`
- **THEN** Maven verifies Core without building Audit

### Requirement: Independent modules
Both module POMs SHALL remain buildable without resolving the aggregator as a parent.

#### Scenario: Separate builds
- **WHEN** a developer installs Core through its own POM and verifies Audit through its own POM with external dependencies available
- **THEN** both builds succeed without an installed aggregator

### Requirement: Aggregator deployment exclusion
The root project SHALL explicitly skip Maven deployment while allowing local installation and preserving module deployment.

#### Scenario: Local installation
- **WHEN** a developer runs `mvn install` from the root
- **THEN** Maven installs the aggregator POM and both modules locally

#### Scenario: Reactor deployment
- **WHEN** the reactor runs deploy against an empty writable alternate file repository
- **THEN** both module JARs and their POMs appear there and no aggregator artifact appears
