package eu.ideya.lingua.bg.interchange;

/** Record boundary and diagnostic identifier shared by readers and writers. */
enum JsonFraming {
	DOCUMENT("json"), ARRAY("json"), LINES("jsonl");

	final String id;

	JsonFraming(String id) {
		this.id = id;
	}
}
