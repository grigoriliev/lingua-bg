# Tasks

## 1. Configure aggregation

- [x] 1.1 Add the root POM with the coordinates and modules in design.md. Set maven.deploy.skip=true only there and leave both module POMs unchanged.

## 2. Verify build and publication boundaries

- [x] 2.1 On JDK 17 with compatible Simplicity, run root `mvn clean verify` using an isolated local repository without Core. Confirm build order, both JARs, class majors 55 and 61 respectively and no Core installation.
- [x] 2.2 Verify Core alone with -pl and Audit with -pl and -am. Seed an older matching Core snapshot in the isolated cache and inspect Maven debug output for the reactor Core path during Audit compilation.
- [x] 2.3 Before installing the aggregator, run standalone Core clean install and Audit clean verify via -f. Report empty test phases explicitly.
- [x] 2.4 Run root install and confirm all three local artifacts. Run DEVELOPMENT.md Core classpath and module-path checks on Java 11 and 17 and Audit Turtle output and exit checks.
- [x] 2.5 Run deploy with altDeploymentRepository targeting an empty temporary file URL using syntax for the effective deploy plugin. Keep remote publication profiles inactive. Verify both module JARs and POMs are present and the aggregator is absent.

## 3. Document and review

- [x] 3.1 Update README.md, DEVELOPMENT.md, ARCHITECTURE.md and openspec/config.yaml for prerequisites, selective builds, standalone installation, smoke checks and deployment scope.
- [x] 3.2 Review the diff for unchanged module coordinates, dependencies, compiler and publication settings. Validate the change strictly and reconcile scenario evidence before archiving.
