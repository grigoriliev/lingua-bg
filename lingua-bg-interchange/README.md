# Lingua-BG Interchange

Build from the repository root with JDK 21 and Maven.

```sh
mvn -f lingua-bg-interchange/pom.xml clean verify
jar=lingua-bg-interchange/target/lingua-bg-interchange-0.1.0-SNAPSHOT.jar
mvn -f lingua-bg-interchange/pom.xml dependency:build-classpath -DincludeScope=runtime -Dmdep.outputFile=target/cp.txt
path="$jar:$(cat lingua-bg-interchange/target/cp.txt)"
```

The examples use a Unix shell. Include every runtime dependency on both launch paths.

## Register a format in a Java application

Save the following files under `example/`. This client defines its own record and
uses a single byte per record. Its registry is local to the application.

`example/module-info.java`

```java
module example {
	requires eu.ideya.lingua.bg.interchange;
}
```

`example/Example.java`

```java
package example;

import eu.ideya.lingua.bg.interchange.ContainerOptions;
import eu.ideya.lingua.bg.interchange.ResourceFormat;
import eu.ideya.lingua.bg.interchange.ResourceRegistry;
import eu.ideya.lingua.bg.interchange.ResourceSource;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

public class Example {
	record Symbol(byte code) {}

	public static void main(String[] args) throws IOException {
		var format = new ResourceFormat<>("symbols", Symbol.class);
		var registry = ResourceRegistry.builder()
			.registerReader(format, (input, sink) -> {
				for(int b; (b = input.read()) != -1;) {
					sink.accept(new Symbol((byte) b));
				}
			})
			.registerWriter(format, (symbols, output) -> {
				for(Symbol symbol : symbols) output.write(symbol.code());
			})
			.build();

		var bytes = new ByteArrayOutputStream();
		var symbols = List.of(new Symbol((byte) 42));
		registry.writer(format).orElseThrow().write(symbols, bytes);
		var input = new ByteArrayInputStream(bytes.toByteArray());
		registry.reader(format).orElseThrow().read(input, System.out::println);
		if(args.length == 1) {
			var source = new ResourceSource(Path.of(args[0]));
			var reader = registry.reader(format).orElseThrow();
			source.visit(ContainerOptions.DEFAULT, (where, payload) ->
				reader.read(payload, System.out::println));
		}
	}
}
```

```sh
javac --module-path "$path" -d example/out example/*.java
java --module-path "$path:example/out" -m example/example.Example
```

Pass an optional file path after `example/example.Example` to feed each payload to the same reader. The visitor borrows the stream for one synchronous call. It may keep the location. The source drains remaining bytes on success and closes its resources even when the reader fails.

Expect `Symbol[code=42]`. Identifiers match `[a-z][a-z0-9-]*`. Each identifier
has one exact record class and at most one handler per direction. The builder
rejects conflicts with `IllegalArgumentException`. Lookups return an empty
`Optional` for a missing direction, unknown ID or different class.
`formats()` lists immutable descriptors in identifier order.

Keep the builder on one thread. Snapshots permit concurrent lookup. Handlers
need no concurrent-use support. They process records sequentially on the
calling thread, preserving order and duplicates. Writers consume the iterable
once and finish their encoding buffers. Readers deliver records incrementally.
Handlers retain no streams or callbacks and propagate the first failure
immediately. Partial results may remain. The caller owns final flushing and
closing even after failure.

## Discover packaged formats

Use the `path` variable from the build example. On the classpath, run

```sh
main=eu.ideya.lingua.bg.interchange.LinguaBGInterchange
java -cp "$path" "$main" --help
java -cp "$path" "$main" formats
```

On the module path, run

```sh
module=eu.ideya.lingua.bg.interchange
java --module-path "$path" -m "$module/$module.LinguaBGInterchange" --help
java --module-path "$path" -m "$module/$module.LinguaBGInterchange" formats
```

Both commands exit with status 0 and leave standard error empty. `--help`
prints usage. `formats` lists one identifier per line in sorted order followed
by a space and `read`, `write` or `read,write`. This release has no built-in
formats, so successful format discovery produces zero bytes. Invalid usage
exits with status 2 and prints usage only to standard error.

## Local containers

Automatic recognition ignores suffixes. It probes up to 1024 bytes for GZip
(`1f 8b`), BZip2 (`BZh`), XZ (`fd 37 7a 58 5a 00`), ZIP local or empty
archive headers, a checksummed 512-byte TAR header or two zero blocks
(empty TAR). Short unmatched prefixes count as plain. Use `--outer plain`
for binary data that looks like a container, including zero-filled files.
Other forced modes require a matching outer signature. Inner layers always
use automatic detection. Inspection follows compression only to the first
archive or plain payload and can succeed before a full visit fails.

Full traversal decodes concatenated GZip, BZip2 and XZ streams as one
payload. XZ decoding allows 64 MiB per decoder. BZip2 uses blocks up to
900 kB. GZip uses a fixed DEFLATE window and limits consecutive single-byte
metadata reads (including file names and comments) to 1 MiB. Integrity
checks detect corruption where the format provides them. They do not
authenticate the input.

TAR supports regular files and directories, including UTF-8 USTAR names,
GNU long names and PAX paths (up to 1 MiB per extension). Links, sparse
and special entries fail. Both archive readers reject empty, absolute,
drive-qualified, backslash, control-character and parent-component names.
No member is ever extracted to disk.

ZIP traversal uses local header order and checks central records, raw
UTF-8 names, sizes and CRCs. Use single-disk ZIPs with stored or deflated
entries. The directory is limited to 64 MiB and one million entries.
Root ZIPs use the local file directly. ZIPs inside other layers share a
separate 64 MiB ceiling on simultaneously buffered encoded ZIP bytes.
Each buffer is released before the next sibling.

Select one exact, case-sensitive name per archive from outside in. Slashes
are literal. Compression adds no name. Duplicate matches retain their
one-based positions in each parent, counting directories and excluding TAR
extension headers. An empty selector visits every leaf. A nonempty selector
with no match fails. Filtering only controls delivery. All entries are checked
and unread bytes are drained, so a later problem can invalidate a listing.

Defaults allow 8 active layers (maximum 64), 100000 cumulative archive entries
and 8589934592 expanded bytes. Entry and byte limits accept positive signed
64-bit integers. Each regular member and each compressor output counts once,
including skipped data. A ZIP member holding 30 bytes of GZip that expand to
12 bytes uses two layers, one entry and 42 bytes. A plain root counts once.

### Inspect and list

With the variables above and the `xz` utility, run the same sample both ways.

```sh
sample=lingua-bg-interchange/target/sample.xz
printf '*' | xz -c > "$sample"
java -cp "$path" "$main" inspect --input "$sample"
java -cp "$path" "$main" list --input "$sample"
java --module-path "$path" -m "$module/$main" inspect --input "$sample"
java --module-path "$path" -m "$module/$main" list --input "$sample"
```

Each prints `xz` and exits 0. Replace the sample path with a local file
and add `--outer MODE`, `--max-depth N`, `--max-entries N` or `--max-bytes N`
as needed. Only `list` accepts `--member NAME`. For example, use
`list --input data.zip --member more.tar --member b` to select `b` inside
`more.tar`. If these are entries 3 and 1, the UTF-8 output is
`zip+tar\t3\tmore.tar\t1\tb\n`, where `\t` denotes a tab and `\n` an LF.
Empty archives yield no inventory lines. Check the exit status before
using the output. Processing errors exit 1 with a diagnostic on standard
error and may leave previously emitted lines on standard output.
