package eu.ideya.lingua.bg.interchange;

import eu.ideya.lingua.bg.interchange.ExtractionReport.Fields;
import eu.ideya.lingua.bg.interchange.JsonValue.ArrayValue;
import eu.ideya.lingua.bg.interchange.JsonValue.NumberValue;
import eu.ideya.lingua.bg.interchange.JsonValue.StringValue;
import eu.ideya.lingua.bg.interchange.PayloadTransform.OutputLimit;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Materialize only selected parts of the ordered XML view for one record. */
final class XmlProjection {
	private final XmlElement root;
	private final Map<ArrayValue, JsonValue> collections = new HashMap<>();
	private final Map<ArrayValue, JsonValue> values = new HashMap<>();
	private int remaining = JsonFormatOptions.DEFAULT.maxRecordBytes();

	XmlProjection(XmlElement root) {
		this.root = root;
	}

	JsonValue select(ResourceProfile.Field field) throws IOException {
		var path = (ArrayValue) field.value();
		boolean texts = field.selector().equals("texts");
		var cache = texts ? collections : values;
		var value = cache.get(path);
		if(value == null) {
			if(texts) {
				var matches = new ArrayList<JsonValue>();
				collect(root, path.elements(), 0, matches);
				value = new ArrayValue(matches);
			} else {
				value = select(root, path.elements(), 0);
			}
			cache.put(path, value);
		}
		return value;
	}

	// Every UTF-16 unit costs at least one JSON byte. Bound new copies while building
	// distinct selections. The JSON writer charges repetitions, escapes and framing.
	private void charge(int units) throws OutputLimit {
		if(units > remaining) throw new OutputLimit();
		remaining -= units;
	}

	private JsonValue select(
		XmlContent item, List<JsonValue> path, int index
	) throws IOException {
		if(index == path.size()) return view(item);
		if(item instanceof XmlElement node && path.get(index) instanceof StringValue key) {
			index++;
			switch(key.value()) {
				case "name" -> {
					if(index == path.size()) return name(node);
				}
				case "attributes" -> {
					if(index == path.size()) return attributes(node);
					if(index + 1 == path.size() && path.get(index) instanceof StringValue attr) {
						for(var entry : node.attributes().entrySet()) {
							if(entry.getKey().expanded().equals(attr.value())) {
								return new StringValue(entry.getValue());
							}
						}
					}
				}
				case "content" -> {
					if(index == path.size()) return content(node);
					if(path.get(index) instanceof NumberValue number) {
						int i = Integer.parseInt(number.token());
						if(i < node.content().size()) {
							return select(node.content().get(i), path, index + 1);
						}
					}
				}
			}
		}
		throw new ProfileMappingException("Missing selection");
	}

	private JsonValue view(XmlContent item) throws OutputLimit {
		if(item instanceof XmlContent.Text text) return new StringValue(text.value());
		var node = (XmlElement) item;
		return new Fields().add("name", name(node)).add("attributes", attributes(node))
			.add("content", content(node)).build();
	}

	private StringValue name(XmlElement node) throws OutputLimit {
		String name = node.name().expanded();
		charge(name.length());
		return new StringValue(name);
	}

	private JsonValue attributes(XmlElement node) throws OutputLimit {
		var attrs = new TreeMap<String, JsonValue>(XmlEncoding::compare);
		for(var entry : node.attributes().entrySet()) {
			String key = entry.getKey().expanded();
			charge(key.length());
			attrs.put(key, new StringValue(entry.getValue()));
		}
		return new JsonValue.ObjectValue(attrs);
	}

	private ArrayValue content(XmlElement node) throws OutputLimit {
		var children = new ArrayList<JsonValue>();
		for(var item : node.content()) children.add(view(item));
		return new ArrayValue(children);
	}

	private void collect(
		XmlElement node, List<JsonValue> path, int index, List<JsonValue> matches
	) throws OutputLimit {
		if(index == path.size()) {
			var text = new StringBuilder();
			append(node, text);
			matches.add(new StringValue(text.toString()));
			return;
		}
		String name = ((StringValue) path.get(index)).value();
		for(var item : node.content()) {
			if(item instanceof XmlElement child && child.name().expanded().equals(name)) {
				collect(child, path, index + 1, matches);
			}
		}
	}

	private void append(XmlElement node, StringBuilder text) throws OutputLimit {
		for(var item : node.content()) {
			switch(item) {
				case XmlContent.Text run -> {
					charge(run.value().length());
					text.append(run.value());
				}
				case XmlElement child -> append(child, text);
			}
		}
	}
}
