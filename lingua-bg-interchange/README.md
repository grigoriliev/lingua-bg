# Lingua-BG Interchange

Build from the repository root with JDK 21 and Maven.

```sh
mvn -f lingua-bg-interchange/pom.xml clean verify
jar=lingua-bg-interchange/target/lingua-bg-interchange-0.1.0-SNAPSHOT.jar
cli="$HOME/.m2/repository/commons-cli/commons-cli/1.11.0/commons-cli-1.11.0.jar"
path="$jar:$cli"
```

The examples use a Unix shell and the default Maven repository. Adjust `cli` for a custom repository.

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

import eu.ideya.lingua.bg.interchange.ResourceFormat;
import eu.ideya.lingua.bg.interchange.ResourceRegistry;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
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
	}
}
```

```sh
javac --module-path "$path" -d example/out example/*.java
java --module-path "$path:example/out" -m example/example.Example
```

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
formats, so successful listing produces zero bytes. Any other invocation
exits with status 2 and prints usage only to standard error.
