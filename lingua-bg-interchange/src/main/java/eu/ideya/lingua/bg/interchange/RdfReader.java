package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;

import eu.ideya.lingua.bg.interchange.RdfStatement.Blank;
import eu.ideya.lingua.bg.interchange.RdfStatement.Iri;
import eu.ideya.lingua.bg.interchange.RdfStatement.Literal;
import eu.ideya.lingua.bg.interchange.RdfStatement.Resource;
import eu.ideya.lingua.bg.interchange.RdfStatement.Scope;
import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.CharacterCodingException;
import java.util.List;
import java.util.Set;
import org.eclipse.rdf4j.model.BNode;
import org.eclipse.rdf4j.model.IRI;
import org.eclipse.rdf4j.model.Literal.BaseDirection;
import org.eclipse.rdf4j.model.Statement;
import org.eclipse.rdf4j.model.Value;
import org.eclipse.rdf4j.model.impl.SimpleValueFactory;
import org.eclipse.rdf4j.rio.RDFParser;
import org.eclipse.rdf4j.rio.helpers.AbstractRDFHandler;
import org.eclipse.rdf4j.rio.helpers.BasicParserSettings;
import org.eclipse.rdf4j.rio.nquads.NQuadsParser;
import org.eclipse.rdf4j.rio.ntriples.NTriplesParser;
import org.eclipse.rdf4j.rio.ntriples.NTriplesParserSettings;
import org.eclipse.rdf4j.rio.turtle.TurtleParser;
import org.eclipse.rdf4j.rio.turtle.TurtleParserSettings;

/** One synchronous Rio handler and blank node namespace per payload. */
final class RdfReader extends AbstractRDFHandler {
	private static final int MAX_IRI_BYTES = 8 << 20;
	private final ResourceFormat<RdfStatement> format;
	private final RdfFormatOptions options;
	private final RecordConsumer<? super RdfStatement> sink;
	private final RdfWriter measure;
	private final Scope scope = new Scope();
	private long number = 1;
	private long prefixBytes;
	private int prefixes;

	RdfReader(
		ResourceFormat<RdfStatement> format,
		RdfFormatOptions options,
		RecordConsumer<? super RdfStatement> sink
	) {
		this.format = format;
		this.options = options;
		this.sink = sink;
		measure = new RdfWriter(format, options, OutputStream.nullOutputStream());
	}

	RecordFormatException error(Reason reason) {
		return new RecordFormatException(format.id(), number, reason);
	}

	void read(InputStream source) throws IOException {
		boolean turtle = format.equals(RdfFormats.TTL);
		RDFParser parser = switch(format.id()) {
			case "nt" -> new NTriplesParser() {
				@Override protected void parseVersionDirective() {
					throw new Abort(error(Reason.SYNTAX));
				}
			};
			case "nq" -> new NQuadsParser() {
				@Override protected void parseVersionDirective() {
					throw new Abort(error(Reason.SYNTAX));
				}
			};
			default -> new TurtleParser() {
				@Override
				protected void setBaseURI(String base) {
					if(base.getBytes(UTF_8).length > MAX_IRI_BYTES) {
						throw new Abort(error(Reason.LIMIT));
					}
					super.setBaseURI(base);
				}

				// Rio normally emits simple objects before checking the separator.
				// Reject a fourth graph term before exposing a default-graph triple.
				@Override
				protected void parseObjectList() throws IOException {
					while(true) {
						int c = peekCodePoint();
						if(c == '(' || c == '[') {
							super.parseObject();
						} else {
							object = parseValue();
							verifyCharacterOrFail(skipWSC(), ",;.]");
							reportStatement(subject, predicate, object);
						}
						if(skipWSC() != ',') return;
						readCodePoint();
						skipWSC();
					}
				}

				@Override
				protected void parseDirective(String directive) throws IOException {
					if(directive.equalsIgnoreCase("version") ||
						directive.equalsIgnoreCase("@version")) {
						throw error(Reason.SYNTAX);
					}
					super.parseDirective(directive);
				}
			};
		};
		if(turtle) parser.set(TurtleParserSettings.CASE_INSENSITIVE_DIRECTIVES, false);
		else parser.set(NTriplesParserSettings.FAIL_ON_INVALID_LINES, true);
		// Rio uses VERIFY_DATATYPE_VALUES for lexical escape errors too.
		// Leave that check enabled but run no semantic datatype validators.
		parser.set(BasicParserSettings.VERIFY_DATATYPE_VALUES, true);
		parser.set(BasicParserSettings.DATATYPE_HANDLERS, List.of());
		parser.set(BasicParserSettings.NORMALIZE_DATATYPE_VALUES, false);
		parser.set(BasicParserSettings.FAIL_ON_UNKNOWN_DATATYPES, false);
		parser.set(BasicParserSettings.PRESERVE_BNODE_IDS, true);
		parser.set(BasicParserSettings.VERIFY_RELATIVE_URIS, true);
		parser.set(BasicParserSettings.VERIFY_URI_SYNTAX, true);
		parser.set(BasicParserSettings.NAMESPACES, Set.of());
		parser.set(BasicParserSettings.PROCESS_ENCODED_TRIPLE_TERMS, false);
		parser.setValueFactory(new SimpleValueFactory() {
			private long next;

			@Override public BNode createBNode() { return super.createBNode("a" + (++next)); }
			@Override public BNode createBNode(String id) { return super.createBNode("l" + id); }
		});
		parser.setRDFHandler(this);
		var input = new RdfInput(source, this, turtle, options.maxRecordBytes());
		try {
			var reader = new InputStreamReader(input, UTF_8.newDecoder());
			parser.parse(reader, turtle ? options.baseIri() : null);
		} catch(Abort ex) {
			if(ex.failure instanceof IOException io) throw io;
			throw (RuntimeException) ex.failure;
		} catch(CharacterCodingException ex) {
			throw error(Reason.ENCODING);
		} catch(RuntimeException ex) {
			throw error(Reason.SYNTAX);
		}
	}

	@Override
	public void handleNamespace(String prefix, String iri) {
		prefixBytes += prefix.getBytes(UTF_8).length + (long) iri.getBytes(UTF_8).length;
		if(++prefixes > 4096 || prefixBytes > 8 << 20) throw new Abort(error(Reason.LIMIT));
	}

	private Resource resource(Value value) {
		if(value instanceof IRI iri) return new Iri(iri.stringValue());
		if(value instanceof BNode node) return new Blank(scope, node.getID());
		throw new Abort(error(Reason.SYNTAX));
	}

	private RdfStatement.Term term(Value value) {
		if(value instanceof org.eclipse.rdf4j.model.Literal literal) {
			if(literal.getBaseDirection() != BaseDirection.NONE) {
				throw new Abort(error(Reason.SYNTAX));
			}
			return new Literal(
				literal.getLabel(),
				new Iri(literal.getDatatype().stringValue()),
				literal.getLanguage().orElse(null)
			);
		}
		return resource(value);
	}

	@Override
	public void handleStatement(Statement st) {
		var record = new RdfStatement(
			resource(st.getSubject()),
			new Iri(st.getPredicate().stringValue()),
			term(st.getObject()),
			st.getContext() == null ? null : resource(st.getContext())
		);
		try {
			measure.accept(record);
			sink.accept(record);
			number++;
		} catch(IOException | RuntimeException ex) {
			throw new Abort(ex);
		}
	}

	/** Keep caller failures distinct from similarly typed parser and decoder failures. */
	static final class Abort extends RuntimeException {
		final Exception failure;

		Abort(Exception failure) {
			this.failure = failure;
		}
	}
}
