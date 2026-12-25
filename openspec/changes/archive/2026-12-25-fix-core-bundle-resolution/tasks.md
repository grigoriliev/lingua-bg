# Tasks

## 1. Core bundle resolution

- [x] 1.1 Install Simplicity containing 4aa248c, pass the Core resolver to its constructor and run Maven clean install for Core on JDK 17. Check major version 55 and unchanged exports.
- [x] 1.2 Update DEVELOPMENT.md with the snapshot prerequisite and extend the smoke consumer to assert locale fallback. Run the packaged dictionary checks on both paths on Java 11 and 17 without access overrides.

## 2. Downstream verification

- [x] 2.1 Run Audit Maven clean verify and the documented Turtle smoke check on Java 17. Compare counts and report empty test phases separately.
