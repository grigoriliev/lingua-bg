package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.RecordFormatException.Reason.LIMIT;
import static eu.ideya.lingua.bg.interchange.RecordFormatException.Reason.SYNTAX;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

final class XmlReader {
	private final XmlFormatOptions options;
	private final RecordConsumer<? super XmlElement> sink;
	private final ArrayDeque<Node> nodes = new ArrayDeque<>();
	private final List<XmlName> path = new ArrayList<>();
	private final XmlInput input;
	private XmlEncoding measure;
	private XmlElement document;

	XmlReader(
		XmlFormatOptions options, InputStream source, RecordConsumer<? super XmlElement> sink
	) {
		this.options = options;
		this.sink = Objects.requireNonNull(sink);
		input = new XmlInput(source);
	}

	void read() throws IOException {
		read(new XmlParser());
	}

	void read(XmlParser parser) throws IOException {
		try {
			var reader = parser.createXMLStreamReader(input.characters());
			try {
				String encoding = reader.getCharacterEncodingScheme();
				if(
					encoding != null && !"UTF-8".equalsIgnoreCase(encoding) ||
					reader.getVersion() != null && !"1.0".equals(reader.getVersion())
				) {
					throw input.error(SYNTAX);
				}
				while(reader.hasNext()) {
					switch(reader.next()) {
						case XMLStreamConstants.START_ELEMENT -> start(reader);
						case XMLStreamConstants.END_ELEMENT -> end();
						case XMLStreamConstants.CHARACTERS, XMLStreamConstants.CDATA,
							XMLStreamConstants.SPACE -> {
							if(!nodes.isEmpty()) nodes.peek().text(reader.getText());
						}
						case XMLStreamConstants.DTD, XMLStreamConstants.ENTITY_REFERENCE ->
							throw input.error(SYNTAX);
						default -> { }
					}
				}
			} finally {
				reader.close();
			}
		} catch(XMLStreamException e) {
			if(input.failure != null) throw input.failure;
			throw input.error(SYNTAX);
		}
		if(document != null) sink.accept(document);
	}

	private void start(XMLStreamReader reader) throws IOException {
		if(path.size() >= options.maxDepth()) throw input.error(LIMIT);
		var name = new XmlName(reader.getName().getNamespaceURI(), reader.getLocalName());
		if(!XmlEncoding.valid(name)) throw input.error(SYNTAX);
		path.add(name);
		if(nodes.isEmpty()) {
			if(!options.recordPath().isEmpty() && !path.equals(options.recordPath())) return;
			measure = new XmlEncoding(input.number, options.maxRecordBytes(), null);
		} else {
			nodes.peek().flushText();
		}
		var attrs = new HashMap<XmlName, String>();
		for(int i = 0; i < reader.getAttributeCount(); i++) {
			var key = reader.getAttributeName(i);
			var attribute = new XmlName(key.getNamespaceURI(), key.getLocalPart());
			attrs.put(attribute, reader.getAttributeValue(i));
		}
		measure.start(name, attrs);
		nodes.push(new Node(name, attrs));
	}

	private void end() throws IOException {
		path.removeLast();
		if(nodes.isEmpty()) return;
		var element = nodes.pop().finish();
		if(!nodes.isEmpty()) {
			nodes.peek().content.add(element);
		} else if(options.recordPath().isEmpty()) {
			document = element;
		} else {
			sink.accept(element);
			input.number++;
		}
	}

	private final class Node {
		final XmlName name;
		final Map<XmlName, String> attrs;
		final List<XmlContent> content = new ArrayList<>();
		final StringBuilder buffer = new StringBuilder();

		Node(XmlName name, Map<XmlName, String> attrs) {
			this.name = name;
			this.attrs = attrs;
		}

		void text(String value) throws IOException {
			if(value.isEmpty()) return;
			if(buffer.isEmpty()) measure.item();
			measure.escape(value, false);
			buffer.append(value);
		}

		void flushText() {
			XmlElement.appendText(content, buffer);
		}

		XmlElement finish() {
			flushText();
			return new XmlElement(name, attrs, content);
		}
	}
}
