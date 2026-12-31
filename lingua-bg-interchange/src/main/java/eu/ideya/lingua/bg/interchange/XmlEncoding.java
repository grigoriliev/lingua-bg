package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.RecordFormatException.Reason.ENCODING;
import static eu.ideya.lingua.bg.interchange.RecordFormatException.Reason.LIMIT;
import static eu.ideya.lingua.bg.interchange.RecordFormatException.Reason.UNREPRESENTABLE;
import static javax.xml.XMLConstants.XMLNS_ATTRIBUTE_NS_URI;
import static javax.xml.XMLConstants.XML_NS_URI;

import java.util.ArrayList;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/** One standalone record. A null destination measures the same events during parsing. */
final class XmlEncoding {
	static final int MARKUP = 1 << 20;
	static final int ATTRIBUTES = 1024;
	private static final String START = "A-Z_a-z\\x{C0}-\\x{D6}\\x{D8}-\\x{F6}\\x{F8}-\\x{2FF}"
		+ "\\x{370}-\\x{37D}\\x{37F}-\\x{1FFF}\\x{200C}-\\x{200D}"
		+ "\\x{2070}-\\x{218F}\\x{2C00}-\\x{2FEF}\\x{3001}-\\x{D7FF}"
		+ "\\x{F900}-\\x{FDCF}\\x{FDF0}-\\x{FFFD}\\x{10000}-\\x{EFFFF}";
	private static final Pattern NAME = Pattern.compile(
		"[" + START + "][" + START + "0-9.·\\x{300}-\\x{36F}\\x{203F}-\\x{2040}-]*"
	);

	private final long number;
	private final StringBuilder output;
	private int remaining;
	private int items;
	private int markup = Integer.MAX_VALUE;

	XmlEncoding(long number, int limit, StringBuilder output) {
		this.number = number;
		this.remaining = limit;
		this.output = output;
	}

	static int compare(String a, String b) {
		int i = 0;
		while(i < a.length() && i < b.length()) {
			int c = a.codePointAt(i);
			int d = b.codePointAt(i);
			if(c != d) return c - d;
			i += Character.charCount(c);
		}
		return a.length() - b.length();
	}

	static boolean valid(XmlName name) {
		return NAME.matcher(name.localName()).matches()
			&& !XMLNS_ATTRIBUTE_NS_URI.equals(name.namespaceUri())
			&& name.namespaceUri().codePoints().allMatch(XmlEncoding::legal);
	}

	static boolean legal(int c) {
		return c == 9 || c == 10 || c == 13 || c >= 32 && c <= 0xD7FF
			|| c >= 0xE000 && c <= 0xFFFD || c >= 0x10000 && c <= 0x10FFFF;
	}

	void item() throws RecordFormatException {
		if(++items > 65536) throw new RecordFormatException("xml", number, LIMIT);
	}

	private void check(int c) throws RecordFormatException {
		if(c >= 0xD800 && c <= 0xDFFF) throw new RecordFormatException("xml", number, ENCODING);
		if(!legal(c)) throw new RecordFormatException("xml", number, UNREPRESENTABLE);
	}

	private void add(String value) throws RecordFormatException {
		for(int i = 0; i < value.length();) {
			int c = value.codePointAt(i);
			put(c);
			i += Character.charCount(c);
		}
	}

	private void put(int c) throws RecordFormatException {
		check(c);
		int bytes = c < 128 ? 1 : c < 2048 ? 2 : c < 65536 ? 3 : 4;
		remaining -= bytes;
		markup -= bytes;
		if(remaining < 0 || markup < 0) throw new RecordFormatException("xml", number, LIMIT);
		if(output != null) output.appendCodePoint(c);
	}

	void escape(String value, boolean attribute) throws RecordFormatException {
		for(int i = 0; i < value.length();) {
			int c = value.codePointAt(i);
			i += Character.charCount(c);
			switch(c) {
				case '&' -> add("&amp;");
				case '<' -> add("&lt;");
				case '>' -> add("&gt;");
				case '\r' -> add("&#xD;");
				case '"' -> { if(attribute) add("&quot;"); else put(c); }
				case '\n' -> { if(attribute) add("&#xA;"); else put(c); }
				case '\t' -> { if(attribute) add("&#x9;"); else put(c); }
				default -> put(c);
			}
		}
	}

	private void bind(XmlName name, Map<String, String> prefixes) throws RecordFormatException {
		if(!valid(name)) {
			for(String part : new String[]{name.namespaceUri(), name.localName()}) {
				for(int i = 0; i < part.length();) {
					int c = part.codePointAt(i);
					check(c);
					i += Character.charCount(c);
				}
			}
			throw new RecordFormatException("xml", number, UNREPRESENTABLE);
		}
		String uri = name.namespaceUri();
		if(!uri.isEmpty() && !XML_NS_URI.equals(uri)) prefixes.put(uri, "");
	}

	private String qualified(XmlName name, Map<String, String> prefixes) {
		String uri = name.namespaceUri();
		if(uri.isEmpty()) return name.localName();
		return (XML_NS_URI.equals(uri) ? "xml" : prefixes.get(uri)) + ":" + name.localName();
	}

	/** Charge both tags now. The writer appends the reserved end tag after the children. */
	String start(XmlName name, Map<XmlName, String> attrs) throws RecordFormatException {
		item();
		if(attrs.size() > ATTRIBUTES) throw new RecordFormatException("xml", number, LIMIT);
		var prefixes = new TreeMap<String, String>(XmlEncoding::compare);
		bind(name, prefixes);
		var keys = new ArrayList<>(attrs.keySet());
		for(var key : keys) {
			item();
			if(key.namespaceUri().isEmpty() && key.localName().equals("xmlns")) {
				throw new RecordFormatException("xml", number, UNREPRESENTABLE);
			}
			bind(key, prefixes);
		}
		if(attrs.size() + prefixes.size() > ATTRIBUTES) {
			throw new RecordFormatException("xml", number, LIMIT);
		}
		int index = 0;
		for(var entry : prefixes.entrySet()) entry.setValue("n" + ++index);
		String tag = qualified(name, prefixes);
		markup = MARKUP;
		add("<");
		add(tag);
		// The closing tag adds a slash and a greater-than sign to this prefix.
		int endBytes = MARKUP - markup + 2;
		for(var entry : prefixes.entrySet()) {
			add(" xmlns:" + entry.getValue() + "=\"");
			escape(entry.getKey(), true);
			add("\"");
		}
		keys.sort((a, b) -> a.namespaceUri().equals(b.namespaceUri())
			? compare(a.localName(), b.localName()) : compare(a.expanded(), b.expanded()));
		for(var key : keys) {
			add(" ");
			add(qualified(key, prefixes));
			add("=\"");
			escape(attrs.get(key), true);
			add("\"");
		}
		add(">");
		if(endBytes > MARKUP || endBytes > remaining) {
			throw new RecordFormatException("xml", number, LIMIT);
		}
		remaining -= endBytes;
		markup = Integer.MAX_VALUE;
		return "</" + tag + ">";
	}

	void write(XmlElement element, int depthLeft) throws RecordFormatException {
		if(depthLeft < 1) throw new RecordFormatException("xml", number, LIMIT);
		String end = start(element.name(), element.attributes());
		for(var child : element.content()) {
			switch(child) {
				case XmlElement nested -> write(nested, depthLeft - 1);
				case XmlContent.Text text -> {
					item();
					escape(text.value(), false);
				}
			}
		}
		output.append(end);
	}
}
