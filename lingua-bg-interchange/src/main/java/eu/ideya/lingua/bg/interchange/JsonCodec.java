package eu.ideya.lingua.bg.interchange;

import static java.nio.charset.StandardCharsets.UTF_8;

import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import com.google.gson.stream.MalformedJsonException;
import eu.ideya.lingua.bg.interchange.JsonValue.ArrayValue;
import eu.ideya.lingua.bg.interchange.JsonValue.BooleanValue;
import eu.ideya.lingua.bg.interchange.JsonValue.NullValue;
import eu.ideya.lingua.bg.interchange.JsonValue.NumberValue;
import eu.ideya.lingua.bg.interchange.JsonValue.ObjectValue;
import eu.ideya.lingua.bg.interchange.JsonValue.StringValue;
import eu.ideya.lingua.bg.interchange.RecordFormatException.Reason;
import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.StringReader;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.util.ArrayList;
import java.util.LinkedHashMap;

/** One bounded frame. Caller streams and callbacks stay outside the parser error boundary. */
record JsonCodec(String id, long number, JsonFormatOptions options) {
	RecordFormatException failure(Reason reason) {
		return new RecordFormatException(id, number, reason);
	}

	JsonValue decode(byte[] bytes) throws RecordFormatException {
		if(bytes.length > options.maxRecordBytes()) throw failure(Reason.LIMIT);
		try {
			String text = UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
			if(text.startsWith("\ufeff")) throw failure(Reason.ENCODING);
			checkNumbers(text);
			var reader = new JsonReader(new StringReader(text));
			reader.setStrictness(Strictness.STRICT);
			reader.setNestingLimit(options.maxDepth());
			JsonValue value = read(reader, 0);
			if(reader.peek() != JsonToken.END_DOCUMENT) throw failure(Reason.SYNTAX);
			return value;
		} catch(RecordFormatException e) {
			throw e;
		} catch(CharacterCodingException e) {
			throw failure(Reason.ENCODING);
		} catch(MalformedJsonException e) {
			// Gson 2.15 reports unpaired escapes through the same type as syntax errors.
			if(e.getMessage().startsWith("Unpaired surrogate")) throw failure(Reason.ENCODING);
			throw failure(Reason.SYNTAX);
		} catch(IOException | IllegalStateException | IllegalArgumentException e) {
			throw failure(Reason.SYNTAX);
		}
	}

	// Gson's numeric lookahead is finite. Detect excessive tokens before it classifies them.
	private void checkNumbers(String text) throws RecordFormatException {
		boolean quoted = false;
		int length = 0;
		for(int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if(quoted && c == '\\') {
				i++;
			} else if(c == '"') {
				quoted = !quoted;
				length = 0;
			} else if(!quoted && "0123456789-+.eE".indexOf(c) >= 0) {
				if(++length > NumberValue.MAX_LENGTH) throw failure(Reason.LIMIT);
			} else {
				length = 0;
			}
		}
	}

	private void checkDepth(int depth) throws RecordFormatException {
		if(depth >= options.maxDepth()) throw failure(Reason.LIMIT);
	}

	private JsonValue read(JsonReader reader, int depth) throws IOException {
		return switch(reader.peek()) {
			case BEGIN_OBJECT -> {
				checkDepth(depth);
				reader.beginObject();
				var members = new LinkedHashMap<String, JsonValue>();
				while(reader.hasNext()) {
					String name = reader.nextName();
					if(members.containsKey(name)) throw failure(Reason.SYNTAX);
					members.put(name, read(reader, depth + 1));
				}
				reader.endObject();
				yield new ObjectValue(members);
			}
			case BEGIN_ARRAY -> {
				checkDepth(depth);
				reader.beginArray();
				var elements = new ArrayList<JsonValue>();
				while(reader.hasNext()) elements.add(read(reader, depth + 1));
				reader.endArray();
				yield new ArrayValue(elements);
			}
			case STRING -> new StringValue(reader.nextString());
			case NUMBER -> new NumberValue(reader.nextString());
			case BOOLEAN -> new BooleanValue(reader.nextBoolean());
			case NULL -> {
				reader.nextNull();
				yield NullValue.INSTANCE;
			}
			default -> throw failure(Reason.SYNTAX);
		};
	}

	ByteArrayOutputStream encode(JsonValue value) throws IOException {
		var bytes = new ByteArrayOutputStream();
		var bounded = new OutputStream() {
			@Override
			public void write(int b) throws IOException {
				if(bytes.size() == options.maxRecordBytes()) throw failure(Reason.LIMIT);
				bytes.write(b);
			}

			@Override
			public void write(byte[] data, int offset, int count) throws IOException {
				if(count > options.maxRecordBytes() - bytes.size()) throw failure(Reason.LIMIT);
				bytes.write(data, offset, count);
			}
		};
		var utf8 = new OutputStreamWriter(bounded, UTF_8);
		var writer = new JsonWriter(new BufferedWriter(utf8));
		writer.setStrictness(Strictness.STRICT);
		write(writer, value, 0);
		writer.flush();
		return bytes;
	}

	private void write(JsonWriter writer, JsonValue value, int depth) throws IOException {
		switch(value) {
			case ObjectValue object -> {
				checkDepth(depth);
				writer.beginObject();
				for(var member : object.members().entrySet()) {
					writer.name(member.getKey());
					write(writer, member.getValue(), depth + 1);
				}
				writer.endObject();
			}
			case ArrayValue array -> {
				checkDepth(depth);
				writer.beginArray();
				for(var element : array.elements()) write(writer, element, depth + 1);
				writer.endArray();
			}
			case StringValue string -> writer.value(string.value());
			case NumberValue number -> writer.jsonValue(number.token());
			case BooleanValue bool -> writer.value(bool.value());
			case NullValue ignored -> writer.nullValue();
		}
	}
}
