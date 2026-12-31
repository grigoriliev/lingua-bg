package eu.ideya.lingua.bg.interchange;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable parsed element. Attributes exclude namespace declarations. Content keeps
 * child order and duplicates, coalesces adjacent text and drops empty runs.
 */
public record XmlElement(
	XmlName name, Map<XmlName, String> attributes, List<XmlContent> content
) implements XmlContent {
	public XmlElement {
		Objects.requireNonNull(name);
		attributes = Map.copyOf(attributes);
		var items = new ArrayList<XmlContent>();
		var text = new StringBuilder();
		for(var item : content) {
			if(item instanceof Text run) {
				text.append(run.value());
			} else {
				appendText(items, text);
				items.add(item);
			}
		}
		appendText(items, text);
		content = List.copyOf(items);
	}

	static void appendText(List<XmlContent> items, StringBuilder text) {
		if(!text.isEmpty()) {
			items.add(new Text(text.toString()));
			text.setLength(0);
		}
	}
}
