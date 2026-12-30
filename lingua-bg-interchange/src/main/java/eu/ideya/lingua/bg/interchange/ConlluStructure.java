package eu.ideya.lingua.bg.interchange;

import static eu.ideya.lingua.bg.interchange.ConlluRow.decimal;

import java.util.regex.Pattern;

/** Shared checks on literal input and caller-created sentences. */
final class ConlluStructure {
	static final int MAX_LINES = 65_536;
	private static final Pattern PLUS = Pattern.compile("#\\h*global\\.columns\\h*=");

	private ConlluStructure() {}

	static ConlluRow parse(String line) {
		String[] f = line.split("\t", 11);
		if(f.length != 10) throw new IllegalArgumentException("Invalid column count");
		return new ConlluRow(f[0], f[1], f[2], f[3], f[4], f[5], f[6], f[7], f[8], f[9]);
	}

	static boolean valid(ConlluSentence sentence) {
		for(String comment : sentence.comments()) {
			if(!comment.startsWith("#") || multiline(comment)) return false;
			if(PLUS.matcher(comment).lookingAt()) return false;
		}
		int words = 0;
		int suffix = 0;
		int spanEnd = 0;
		int maxHead = 0;
		boolean pending = false;
		for(var row : sentence.rows()) {
			if(!validFields(row)) return false;
			if(pending && row.kind() != ConlluRow.Kind.WORD) return false;
			String id = row.id();
			switch(row.kind()) {
				case WORD -> {
					if(decimal(id) != ++words) return false;
					pending = false;
					suffix = 0;
					if(!row.head().equals("_")) {
						int head = decimal(row.head());
						if(head < 0) return false;
						maxHead = Math.max(maxHead, head);
					}
				}
				case MULTIWORD_TOKEN -> {
					if(words < spanEnd) return false;
					int split = id.indexOf('-');
					int start = decimal(id.substring(0, split));
					spanEnd = decimal(id.substring(split + 1));
					if(start != words + 1 || spanEnd <= start) return false;
					pending = true;
				}
				case EMPTY_NODE -> {
					int split = id.indexOf('.');
					if(decimal(id.substring(0, split)) != words) return false;
					if(decimal(id.substring(split + 1)) != ++suffix) return false;
				}
			}
		}
		return words > 0 && words >= spanEnd && words >= maxHead;
	}

	private static boolean validFields(ConlluRow row) {
		var fields = row.fields();
		for(int i = 0; i < fields.size(); i++) {
			String field = fields.get(i);
			if(field.isEmpty() || multiline(field) || field.contains("\t")) return false;
			if(i != 1 && i != 2 && i != 9 && field.contains(" ")) return false;
		}
		return switch(row.kind()) {
			case WORD -> true;
			case EMPTY_NODE -> row.head().equals("_") && row.deprel().equals("_")
				&& !row.deps().equals("_");
			case MULTIWORD_TOKEN -> row.lemma().equals("_") && row.upos().equals("_")
				&& row.xpos().equals("_") && row.head().equals("_") && row.deprel().equals("_")
				&& row.deps().equals("_") && (row.feats().equals("_")
					|| row.feats().equals("Typo=Yes"));
		};
	}

	private static boolean multiline(String value) {
		return value.contains("\r") || value.contains("\n");
	}
}
