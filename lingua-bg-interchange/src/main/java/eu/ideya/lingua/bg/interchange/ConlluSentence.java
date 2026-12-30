package eu.ideya.lingua.bg.interchange;

import java.util.List;

/**
 * One sentence in encounter order. Both lists are copied and reject null elements.
 * Comments include the leading hash but no line ending. The codecs check structure
 * (including consecutive word IDs and HEAD references) without validating the graph,
 * requiring complete annotations or normalizing Unicode.
 */
public record ConlluSentence(List<String> comments, List<ConlluRow> rows) {
	public ConlluSentence {
		comments = List.copyOf(comments);
		rows = List.copyOf(rows);
	}
}
