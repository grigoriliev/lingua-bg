package eu.ideya.lingua.bg.interchange;

import java.util.Objects;

/** One child element or a run of parsed text, in document order. */
public sealed interface XmlContent permits XmlElement, XmlContent.Text {
	/** Literal characters, including significant whitespace. */
	record Text(String value) implements XmlContent {
		public Text {
			Objects.requireNonNull(value);
		}
	}
}
