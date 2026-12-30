package eu.ideya.lingua.bg.interchange;

import eu.ideya.lingua.bg.interchange.HunspellAffRecord.ClassHeader;
import eu.ideya.lingua.bg.interchange.HunspellAffRecord.Directive;
import eu.ideya.lingua.bg.interchange.HunspellAffRecord.Rule;
import eu.ideya.lingua.bg.interchange.HunspellDicRecord.Entry;

/** Structural checks shared by factories, readers and writers. */
final class HunspellSyntax {
	private HunspellSyntax() {}

	static long count(String digits) {
		for(int i = 0; i < digits.length(); i++) {
			char c = digits.charAt(i);
			if(c < '0' || c > '9') throw new IllegalArgumentException();
		}
		return Long.parseLong(digits);
	}

	private static boolean space(char c) {
		return c == ' ' || c == '\t';
	}

	private static int skip(String raw, int i) {
		while(i < raw.length() && space(raw.charAt(i))) i++;
		return i;
	}

	static boolean blank(String raw) {
		return skip(raw, 0) == raw.length();
	}

	private static void checkLine(String raw) {
		if(raw.indexOf('\r') >= 0 || raw.indexOf('\n') >= 0) throw new IllegalArgumentException();
	}

	private static boolean letter(char c) {
		return c >= 'A' && c <= 'Z' || c >= 'a' && c <= 'z';
	}

	private static boolean tag(String raw, int start) {
		return raw.length() - start >= 3 && letter(raw.charAt(start))
			&& letter(raw.charAt(start + 1)) && raw.charAt(start + 2) == ':';
	}

	static Entry entry(String raw) {
		checkLine(raw);
		int end = raw.length();
		String morphology = null;
		for(int i = 0; i < end;) {
			if(!space(raw.charAt(i))) {
				i++;
				continue;
			}
			int start = i;
			boolean tab = false;
			while(i < end && space(raw.charAt(i))) tab |= raw.charAt(i++) == '\t';
			if(tab || tag(raw, i)) {
				if(i == end) throw new IllegalArgumentException();
				morphology = raw.substring(i);
				end = start;
			}
		}

		String flags = null;
		for(int i = 1; i < end; i++) {
			if(raw.charAt(i) != '/' || raw.charAt(i - 1) == '\\') continue;
			if(i + 1 == end) throw new IllegalArgumentException();
			flags = raw.substring(i + 1, end);
			if(flags.indexOf(' ') >= 0) throw new IllegalArgumentException();
			end = i;
			break;
		}
		String word = raw.substring(0, end).replace("\\/", "/");
		if(word.isEmpty() || blank(raw)) throw new IllegalArgumentException();
		return new Entry(raw, word, flags, morphology);
	}

	static HunspellAffRecord affix(String raw, boolean rule) {
		checkLine(raw);
		var tokens = new Tokens(raw);
		if(tokens.offset == raw.length()) return new HunspellAffRecord.Blank(raw);
		if(raw.charAt(tokens.offset) == '#') return new HunspellAffRecord.Comment(raw);
		String name = tokens.required();
		String args = tokens.tail();
		if(!name.equals("PFX") && !name.equals("SFX")) {
			if(name.equals("SET") && !"UTF-8".equalsIgnoreCase(tokens.next())) {
				throw new IllegalArgumentException();
			}
			return new Directive(raw, name, args);
		}
		String flag = tokens.required();
		String third = tokens.required();
		String fourth = tokens.required();
		if(rule) {
			return new Rule(raw, name, args, flag, third, fourth, tokens.next(), tokens.tail());
		}
		if(!third.equals("Y") && !third.equals("N")) throw new IllegalArgumentException();
		count(fourth);
		if(tokens.offset < raw.length() && raw.charAt(tokens.offset) != '#') {
			throw new IllegalArgumentException();
		}
		return new ClassHeader(raw, name, args, flag, third, fourth);
	}

	/** Consume only the required prefix, keeping internal and trailing spaces in tails. */
	private static final class Tokens {
		private final String raw;
		private int offset;

		Tokens(String raw) {
			this.raw = raw;
			offset = skip(raw, 0);
		}

		String next() {
			if(offset == raw.length()) return null;
			int start = offset;
			while(offset < raw.length() && !space(raw.charAt(offset))) offset++;
			String token = raw.substring(start, offset);
			offset = skip(raw, offset);
			return token;
		}

		String required() {
			String token = next();
			if(token == null) throw new IllegalArgumentException();
			return token;
		}

		String tail() {
			return offset == raw.length() ? null : raw.substring(offset);
		}
	}
}
