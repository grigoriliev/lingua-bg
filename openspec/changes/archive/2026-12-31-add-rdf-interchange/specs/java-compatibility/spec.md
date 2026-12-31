## RENAMED Requirements

- FROM: `### Requirement: Audit targets Java 21`
- TO: `### Requirement: Audit targets Java 25`
- FROM: `### Requirement: Java 21 tests`
- TO: `### Requirement: Java 25 tests`
- FROM: `### Requirement: Interchange targets Java 21`
- TO: `### Requirement: Interchange targets Java 25`

## MODIFIED Requirements

### Requirement: Core supports Java 11
The Core production build on JDK 25 SHALL enforce Java 11 language and platform API limits and produce a JAR usable on Java 11 with its runtime dependencies.

#### Scenario: Java 11 consumer
- **WHEN** a Java 11 application loads the packaged Core module with compatible Simplicity and looks up a stored lemma
- **THEN** the lookup returns that lemma and Core class files have major version 55

#### Scenario: Newer platform API in production
- **WHEN** Core production code calls Stream.toList() on JDK 25
- **THEN** compilation fails because the method is unavailable in Java 11

### Requirement: Core resolves packaged resource bundles
Core SHALL load its errors, labels and messages on the classpath and module path on Java 11, 17, 21 and 25 with compatible Simplicity while keeping its resource package closed and requiring no access overrides.

#### Scenario: Initialize grammar labels
- **WHEN** a consumer converts Ncfs using BTBUtils and inserts книга as a lemma
- **THEN** initialization succeeds and lookup returns the stored lemma

#### Scenario: Reload with fallback
- **WHEN** a consumer changes the locale from en_US to bg_BG with only root bundles packaged
- **THEN** all three bundles reload successfully and WordEntry.lemma retains its root label

### Requirement: Audit targets Java 25
Audit SHALL build on JDK 25 and distribute Java 25 classes runnable with its dependencies on Java 25.

#### Scenario: Packaged audit
- **WHEN** the packaged auditor processes an empty local Turtle file on Java 25
- **THEN** it prints only the audit heading on standard output and its own classes have major version 69

### Requirement: Java 25 tests
Core, Audit and Interchange SHALL support compiling and running tests on JDK 25 with Java 25 language features and APIs.

#### Scenario: Test uses a record
- **WHEN** any of the three projects compiles and executes a test using a record on JDK 25
- **THEN** the test runs with class file major version 69 and the production JAR excludes the test classes

### Requirement: Interchange targets Java 25
Interchange SHALL build on JDK 25 and distribute Java 25 classes runnable with its runtime dependencies on Java 25.

#### Scenario: Packaged Interchange
- **WHEN** a developer runs the packaged Interchange help command on Java 25 with its runtime dependencies, first on the classpath and then on the module path
- **THEN** both invocations succeed with identical help and the Interchange production classes have major version 69
