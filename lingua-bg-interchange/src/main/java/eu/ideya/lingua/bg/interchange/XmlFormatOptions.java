package eu.ideya.lingua.bg.interchange;

import java.util.List;

/**
 * @param maxRecordBytes positive standalone encoded size limit, excluding any wrapper
 * @param maxDepth root at one, including skipped elements and output wrapper, up to 128
 * @param recordPath absolute input path or an empty list for validated document mode
 * @param wrapper output wrapper name or null for a single document
 */
public record XmlFormatOptions(
	int maxRecordBytes, int maxDepth, List<XmlName> recordPath, XmlName wrapper
) {
	/** Whole documents with an 8 MiB record budget and depth 64. */
	public static final XmlFormatOptions DEFAULT = new XmlFormatOptions(
		8 << 20, 64, List.of(), null
	);

	public XmlFormatOptions {
		recordPath = List.copyOf(recordPath);
		if(!recordPath.stream().allMatch(XmlEncoding::valid)) {
			throw new IllegalArgumentException("Invalid XML path");
		}
		if(maxRecordBytes < 1 || maxDepth < 1 || maxDepth > 128 || recordPath.size() > maxDepth) {
			throw new IllegalArgumentException("Invalid XML limits");
		}
	}
}
