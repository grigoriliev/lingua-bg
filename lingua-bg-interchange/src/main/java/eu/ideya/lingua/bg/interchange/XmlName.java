package eu.ideya.lingua.bg.interchange;

import java.util.Objects;

/**
 * An expanded name without prefix spelling. Use an empty URI for no namespace.
 * Writers validate XML syntax so failures can identify the affected record.
 */
public record XmlName(String namespaceUri, String localName) {
	public XmlName {
		Objects.requireNonNull(namespaceUri);
		Objects.requireNonNull(localName);
	}

	/** A name in no namespace. */
	public XmlName(String localName) {
		this("", localName);
	}

	/** @return the profile spelling, either local or {URI}local */
	public String expanded() {
		return namespaceUri.isEmpty() ? localName : "{" + namespaceUri + "}" + localName;
	}
}
