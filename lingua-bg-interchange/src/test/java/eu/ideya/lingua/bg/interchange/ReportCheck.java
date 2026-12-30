package eu.ideya.lingua.bg.interchange;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.UUID;

/** Independent consumer for small fixtures. Reject inconsistent evidence. */
final class ReportCheck {
	static List<JsonObject> parse(String text) {
		assertTrue(text.endsWith("\n"));
		var events = text.lines().map(line -> JsonParser.parseString(line).getAsJsonObject())
			.toList();
		var start = events.getFirst();
		assertEquals("start", start.get("event").getAsString());
		var id = UUID.fromString(start.get("runId").getAsString());
		boolean records = start.get("mode").getAsString().equals("RECORDS");
		long payloads = 0, input = 0, accepted = 0, completed = 0, filtered = 0;
		boolean source = false;
		for(int i = 0; i < events.size(); i++) {
			var event = events.get(i);
			assertEquals(1, number(event, "schemaVersion"));
			assertEquals(i + 1, number(event, "seq"));
			assertEquals(id.toString(), event.get("runId").getAsString());
			switch(event.get("event").getAsString()) {
				case "start" -> assertEquals(0, i);
				case "source" -> {
					assertEquals(1, i);
					source = true;
				}
				case "payload" -> {
					assertTrue(records && source);
					assertEquals(++payloads, number(event, "payload"));
					input = 0;
				}
				case "record" -> {
					assertTrue(payloads > 0);
					assertEquals(payloads, number(event, "payload"));
					assertEquals(++input, number(event, "input"));
					long count = range(event, accepted);
					if(count == 0) filtered++;
					accepted += count;
					completed++;
				}
				case "success", "failure" -> {
					assertEquals(events.size() - 1, i);
					boolean success = event.get("event").getAsString().equals("success");
					assertEquals(success, event.has("outputBytes"));
					assertEquals(success, event.has("outputSha256"));
					var totals = event.getAsJsonObject("totals");
					long decoded = number(totals, "decoded");
					long done = number(totals, "completed");
					assertTrue(decoded == done || !success && decoded == done + 1);
					assertTrue(number(totals, "filtered") <= done);
					assertTrue(number(totals, "accepted") >= done - number(totals, "filtered"));
					if(success) assertTrue(source);
					else assertEquals(!records, event.get("position").isJsonNull());
					if(records) {
						if(decoded > done) {
							var partial = event.getAsJsonObject("position");
							assertEquals(payloads, number(partial, "payload"));
							assertEquals(input + 1, number(partial, "input"));
							accepted += range(partial, accepted);
						}
						assertEquals(payloads, number(totals, "payloads"));
						assertEquals(completed, done);
						assertEquals(filtered, number(totals, "filtered"));
						assertEquals(accepted, number(totals, "accepted"));
					}
					return events;
				}
				default -> fail("Unexpected event");
			}
		}
		return fail("Missing terminal event");
	}

	private static long range(JsonObject record, long accepted) {
		long count = number(record, "outputCount");
		assertFalse(count < 0);
		if(count == 0) assertTrue(record.get("firstOutput").isJsonNull());
		else assertEquals(accepted + 1, number(record, "firstOutput"));
		return count;
	}

	private static long number(JsonObject object, String name) {
		return Long.parseLong(object.get(name).getAsString());
	}
}
