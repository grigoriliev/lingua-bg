package eu.ideya.lingua.bg.interchange;

import eu.ideya.lingua.bg.interchange.HunspellAffRecord.ClassHeader;
import eu.ideya.lingua.bg.interchange.HunspellAffRecord.Directive;
import eu.ideya.lingua.bg.interchange.HunspellAffRecord.Rule;

/** One instance per payload or output session. */
abstract class HunspellParser<T> {
	abstract T parse(String raw);
	abstract boolean complete();

	static final class Dictionary extends HunspellParser<HunspellDicRecord> {
		private boolean counted;

		@Override
		HunspellDicRecord parse(String raw) {
			if(!counted) {
				var count = HunspellDicRecord.count(raw);
				counted = true;
				return count;
			}
			if(HunspellSyntax.blank(raw)) return new HunspellDicRecord.Blank(raw);
			return HunspellDicRecord.entry(raw);
		}

		@Override
		boolean complete() {
			return counted;
		}
	}

	static final class Affix extends HunspellParser<HunspellAffRecord> {
		private String direction;
		private String flag;
		private long remaining;

		@Override
		HunspellAffRecord parse(String raw) {
			var value = HunspellSyntax.affix(raw, remaining > 0);
			switch(value) {
				case ClassHeader header -> {
					direction = header.directive();
					flag = header.flag();
					remaining = Long.parseLong(header.count());
				}
				case Rule rule -> {
					if(!direction.equals(rule.directive()) || !flag.equals(rule.flag())) {
						throw new IllegalArgumentException();
					}
					remaining--;
				}
				case Directive ignored when remaining > 0 -> throw new IllegalArgumentException();
				default -> { /* Layout and ordinary directives leave the counter unchanged. */ }
			}
			return value;
		}

		@Override
		boolean complete() {
			return remaining == 0;
		}
	}
}
