# Design

## Context

Audit declares Core 0.1.0-SNAPSHOT as a Maven dependency. That edge orders the reactor independently of JPMS. Simplicity must already be resolvable.

## Goals / Non-Goals

Provide one build entry point and keep standalone commands working. Exclude release automation, plugin alignment, version coupling and Java code changes.

## Decisions

Use a packaging=pom project eu.ideya.lingua.bg:lingua-bg-aggregator:0.1.0-SNAPSHOT listing lingua-bg-core and lingua-bg-audit. The distinct name avoids the original lingua-bg JAR coordinates seen in 5935e07. Keep the root version independent.

A shared parent would introduce a new resolution requirement for standalone consumers. Leave both POMs untouched so Core targets 11, Audit targets 17 and tests target 17. APIs, exports, data formats and CLI behavior remain unchanged.

Set maven.deploy.skip=true in root properties only. A command-line skip would also suppress the modules. Leave install enabled. Exercise deployment using an isolated file destination without activating sonatype-repo.

## Risks / Trade-offs

Version drift can cause Audit to resolve an external Core. Verify with a local repository lacking Core and check matching dependency coordinates when versions change. Separate Audit classpath generation after verify can still see stale Core. Use root install before standalone smoke commands. Removing the root POM and reverting documentation restores the previous workflow.
