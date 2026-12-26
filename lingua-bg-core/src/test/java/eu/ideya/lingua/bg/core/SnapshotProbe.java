package eu.ideya.lingua.bg.core;

/** Run in a fresh JVM so the first allocated entry has ID 1. */
public final class SnapshotProbe {
	public static void main(String[] args) throws Exception {
		var dict = new BgDictionary();
		switch (args[0]) {
			case "write" -> {
				var lemma = dict.addWord("книга", 335544338, -1);
				var form = dict.addWord("книги", 335544354, lemma.id);
				if (lemma.id != 1 || form.id != 2) throw new AssertionError("Unexpected initial IDs");
				dict.writeToFile(args[1]);
				System.out.println("written " + lemma.id + " " + form.id);
			}
			case "read" -> {
				dict.readFromFile(args[1]);
				var lemma = dict.getLemmas("книга")[0];
				var next = new WordEntry("гора", -1, 335544338);
				System.out.println("restored " + lemma.id + " allocated " + next.id);
			}
			default -> throw new IllegalArgumentException(args[0]);
		}
	}
}
