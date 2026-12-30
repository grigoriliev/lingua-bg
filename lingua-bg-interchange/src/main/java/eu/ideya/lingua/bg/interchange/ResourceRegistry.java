package eu.ideya.lingua.bg.interchange;

import static java.util.Objects.requireNonNull;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Immutable snapshot of registered formats. Lookups are safe to share across threads.
 * The registry does not synchronize access to the handlers themselves.
 */
public final class ResourceRegistry {
	/** Capabilities for a single identifier and record class. */
	public record Descriptor(String id, Class<?> recordType, boolean canRead, boolean canWrite) {}

	private record Entry<T>(
		ResourceFormat<T> format, ResourceReader<T> reader, ResourceWriter<T> writer
	) {
		Descriptor descriptor() {
			return new Descriptor(format.id(), format.recordType(), reader != null, writer != null);
		}
	}

	private final Map<String, Entry<?>> entries;
	private final List<Descriptor> formats;

	private ResourceRegistry(TreeMap<String, Entry<?>> entries) {
		this.entries = Map.copyOf(entries);
		formats = entries.values().stream().map(Entry::descriptor).toList();
	}

	/** Start an empty registry. */
	public static Builder builder() {
		return new Builder();
	}

	/** Return an immutable list sorted by identifier. */
	public List<Descriptor> formats() {
		return formats;
	}

	/** Return the reader if both identifier and class match and reading is supported. */
	public <T> Optional<ResourceReader<T>> reader(ResourceFormat<T> format) {
		return Optional.ofNullable(matching(entries.get(format.id()), format)).map(Entry::reader);
	}

	/** Return the writer if both identifier and class match and writing is supported. */
	public <T> Optional<ResourceWriter<T>> writer(ResourceFormat<T> format) {
		return Optional.ofNullable(matching(entries.get(format.id()), format)).map(Entry::writer);
	}

	/**
	 * Return the same writer as {@link #writer} if it supports sessions. An iterable-only
	 * writer, missing registration or mismatched record class yields an empty result.
	 */
	public <T> Optional<StreamingResourceWriter<T>> streamingWriter(ResourceFormat<T> format) {
		var handler = writer(format).orElse(null);
		return handler instanceof StreamingResourceWriter<T> streaming
			? Optional.of(streaming) : Optional.empty();
	}

	// Entry construction ties both handlers to the exact class token checked here.
	@SuppressWarnings("unchecked")
	private static <T> Entry<T> matching(Entry<?> entry, ResourceFormat<T> format) {
		return entry != null && entry.format().equals(format) ? (Entry<T>) entry : null;
	}

	/** Single-threaded builder. Rejected registrations leave the builder unchanged. */
	public static final class Builder {
		private final TreeMap<String, Entry<?>> entries = new TreeMap<>();

		private Builder() {}

		/**
		 * Add a reader for this format.
		 * @throws IllegalArgumentException for a duplicate reader or conflicting record class
		 */
		public <T> Builder registerReader(ResourceFormat<T> format, ResourceReader<T> reader) {
			var entry = existingOrEmpty(format);
			if(entry.reader() != null) {
				throw new IllegalArgumentException("Duplicate reader: " + format.id());
			}
			entries.put(format.id(), new Entry<>(format, requireNonNull(reader), entry.writer()));
			return this;
		}

		/**
		 * Add a writer for this format.
		 * @throws IllegalArgumentException for a duplicate writer or conflicting record class
		 */
		public <T> Builder registerWriter(ResourceFormat<T> format, ResourceWriter<T> writer) {
			var entry = existingOrEmpty(format);
			if(entry.writer() != null) {
				throw new IllegalArgumentException("Duplicate writer: " + format.id());
			}
			entries.put(format.id(), new Entry<>(format, entry.reader(), requireNonNull(writer)));
			return this;
		}

		private <T> Entry<T> existingOrEmpty(ResourceFormat<T> format) {
			var current = entries.get(format.id());
			if(current == null) return new Entry<>(format, null, null);
			var entry = matching(current, format);
			if(entry == null) {
				throw new IllegalArgumentException("Conflicting record class: " + format.id());
			}
			return entry;
		}

		/** Take an independent snapshot of the current registrations. */
		public ResourceRegistry build() {
			return new ResourceRegistry(entries);
		}
	}
}
