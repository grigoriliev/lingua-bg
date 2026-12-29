# Java compatibility

## ADDED Requirements

### Requirement: Interchange targets Java 21
Interchange SHALL build on JDK 21 and distribute Java 21 classes runnable with its runtime dependencies on Java 21.

#### Scenario: Packaged Interchange
- **WHEN** a developer runs the packaged Interchange help command on Java 21 with its runtime dependencies, first on the classpath and then on the module path
- **THEN** both invocations succeed with identical help and the Interchange production classes have major version 65

## MODIFIED Requirements

### Requirement: Java 21 tests
Core, Audit and Interchange SHALL support compiling and running tests on JDK 21 with Java 21 language features and APIs.

#### Scenario: Test uses a record
- **WHEN** any of the three projects compiles and executes a test using a record on JDK 21
- **THEN** the test runs with class file major version 65 and the production JAR excludes the test classes
