package eu.ideya.lingua.bg.interchange;

import com.ctc.wstx.api.ReaderConfig;
import com.ctc.wstx.api.WstxInputProperties;
import com.ctc.wstx.stax.WstxInputFactory;
import com.ctc.wstx.util.SymbolTable;
import java.io.IOException;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;

/** Explicit provider and per-payload settings. Never resolve a system identifier. */
final class XmlParser extends WstxInputFactory {
	XmlParser() throws IOException {
		configure(this);
	}

	static void configure(XMLInputFactory factory) throws IOException {
		try {
			factory.setProperty(IS_NAMESPACE_AWARE, true);
			factory.setProperty(IS_COALESCING, false);
			factory.setProperty(IS_VALIDATING, false);
			factory.setProperty(SUPPORT_DTD, false);
			factory.setProperty(IS_SUPPORTING_EXTERNAL_ENTITIES, false);
			factory.setProperty(WstxInputProperties.P_LAZY_PARSING, false);
			factory.setProperty(WstxInputProperties.P_MAX_ATTRIBUTE_SIZE, XmlEncoding.MARKUP);
			factory.setProperty(
				WstxInputProperties.P_MAX_ATTRIBUTES_PER_ELEMENT, XmlEncoding.ATTRIBUTES
			);
			factory.setXMLResolver((publicId, systemId, base, namespace) -> {
				throw new XMLStreamException("External access denied");
			});
		} catch(IllegalArgumentException e) {
			throw new IOException("Cannot configure XML parser");
		}
	}

	@Override
	public ReaderConfig createPrivateConfig() {
		// Woodstox compares canonical names by identity. Keep that invariant
		// without its strong reference to every distinct name in the payload.
		return getConfig().createNonShared(new SymbolTable() {
			@Override
			public String findSymbol(char[] chars, int start, int length, int hash) {
				return new String(chars, start, length).intern();
			}

			@Override
			public String findSymbol(String name) {
				return name.intern();
			}
		});
	}
}
