# streaming-record-pipeline Specification

## Purpose

Connect a synchronous record source to a typed writer so applications can transform large linguistic resources in order without collecting the records first.

## Requirements

### Requirement: Incremental transfer
A Java caller SHALL be able to transfer records directly from a reader to a compatible streaming writer. The pipeline SHALL process records on the calling thread in encounter order, preserving duplicates. Each emission SHALL reach the destination before the emitting call returns. Pipeline storage SHALL be independent of total record count.

#### Scenario: Early output
- **GIVEN** a reader that withholds its second record until the writer has accepted the first
- **WHEN** a caller transfers two identical records
- **THEN** both are accepted in order on the caller's thread and the first acceptance completes before the reader delivers the second

#### Scenario: Single pass
- **WHEN** a single-use source generates a sequence larger than the available heap and a counting destination discards each value
- **THEN** transfer visits the source once and the destination count equals the number generated

### Requirement: Typed transformations
A transform SHALL receive one input and a synchronous output callback. It may emit zero, one or several records of the declared output type. Callers SHALL be able to compose compatible transforms. Each emission SHALL pass through all remaining stages before the next emission proceeds. Transforms MUST use the callback only during the call and propagate downstream failures.

#### Scenario: Filter and expand
- **GIVEN** rows with fields `["и","ѝ"]`, `[""]` and `["кни́га","кни́га"]`
- **WHEN** the first transform emits every field as a string and the second skips empty strings
- **THEN** the destination receives `и`, `ѝ`, `кни́га` and `кни́га` in that order with unchanged code points

#### Scenario: Failure within one expansion
- **WHEN** the destination fails on the second of three emissions for the first input
- **THEN** the third emission and the next input are never processed and the original failure reaches the caller

### Requirement: Output session lifecycle
A streaming writer SHALL open a fresh session per output operation. A session SHALL accept records while open, finish explicitly once on success and release its resources on close. Closing an unfinished session SHALL discard pending finalization without writing success markers. Closing SHALL be idempotent. Sessions SHALL leave caller streams open and final stream flushing to the caller.

#### Scenario: Successful transfer
- **WHEN** a source completes normally
- **THEN** the pipeline finishes its single session once after the source returns and closes it once before reporting success
- **AND** the caller can continue using both streams

#### Scenario: No emissions
- **WHEN** a source is empty or every record is filtered out
- **THEN** the pipeline still opens, finishes and closes one session with no record acceptances

#### Scenario: Abandoned session
- **WHEN** a direct client closes an open session twice without finishing
- **THEN** cleanup runs once and no success trailer is emitted

#### Scenario: Terminal states
- **WHEN** a client attempts to accept another record or finish after successful finish, failed acceptance, failed finish or close
- **THEN** the call fails with `IllegalStateException` without additional output
- **AND** closing the session remains safe

### Requirement: Failure propagation
The pipeline SHALL stop at the first propagated failure without retrying, reordering or rolling back output. It SHALL preserve the primary exception, close every successfully opened session, and suppress a distinct cleanup exception on an earlier failure. No successful result SHALL be reported if opening, processing, finishing or cleanup fails.

#### Scenario: Opening fails
- **WHEN** the writer fails to open a session
- **THEN** the source remains untouched and the caller receives the opening failure

#### Scenario: Processing and cleanup both fail
- **WHEN** a reader, transform or destination raises an I/O or runtime exception and session cleanup also fails
- **THEN** the original exception reaches the caller with the cleanup exception suppressed
- **AND** no finish is attempted and earlier bytes may remain visible

#### Scenario: Finish or close fails
- **WHEN** finishing fails
- **THEN** the session is closed without retrying finish and the finish error is propagated
- **AND** if only close fails after a successful finish, the close error reaches the caller

### Requirement: One output across payloads
A caller SHALL be able to supply a synchronous producer covering an entire container visit. The pipeline SHALL keep one session across selected payloads, preserve visitation order and finish only after the producer returns normally. The producer MUST honor borrowed input lifetimes and propagate processing errors.

#### Scenario: Multiple matching members
- **WHEN** two matching archive members each contain one TSV row and the first ends without a newline
- **THEN** one CSV session receives two separate rows in traversal order without an extra boundary record

#### Scenario: Late container failure
- **WHEN** traversal fails after the last selected record was accepted, including during validation of a filtered member
- **THEN** the session is closed without finish and the traversal error reaches the caller even if all selected bytes have already been written
