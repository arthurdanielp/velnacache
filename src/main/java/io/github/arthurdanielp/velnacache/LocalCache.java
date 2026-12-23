package io.github.arthurdanielp.velnacache;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.LongSupplier;

/** All state and both indexes are guarded by this instance's monitor. */
final class LocalCache<K, V> implements Cache<K, V> {
    private static final class Entry<V> {
        V value;
        long deadline;
        long frequency;
    }

    private final int capacity;
    private final long defaultTtl;
    private final LongSupplier clock;
    private final long origin;
    private final LinkedHashMap<K, Entry<V>> entries;
    private final OrderedIndex<K> deadlines = new OrderedIndex<>();
    private final OrderedIndex<K> frequencies;
    private long hits;
    private long misses;
    private long expirations;
    private long evictions;

    LocalCache(int capacity, long ttl, EvictionPolicy policy, LongSupplier clock) {
        this.capacity = capacity;
        this.defaultTtl = ttl;
        this.clock = clock;
        origin = clock.getAsLong();
        entries = new LinkedHashMap<>(16, 0.75f, policy == EvictionPolicy.LRU);
        frequencies = policy == EvictionPolicy.LFU ? new OrderedIndex<>() : null;
    }

    private long purge() {
        long now = clock.getAsLong() - origin;
        while (deadlines.due(now)) {
            discard(deadlines.first());
            expirations++;
        }
        return now;
    }

    private Entry<V> discard(K key) {
        Entry<V> entry = entries.remove(key);
        if (entry != null) {
            if (entry.deadline != 0) deadlines.remove(entry.deadline, key);
            if (frequencies != null) frequencies.remove(entry.frequency, key);
        }
        return entry;
    }

    private void touch(K key, Entry<V> entry) {
        if (frequencies == null) return;
        if (entry.frequency > 0) frequencies.remove(entry.frequency, key);
        if (entry.frequency < Long.MAX_VALUE) entry.frequency++;
        frequencies.add(entry.frequency, key);
    }

    @Override
    public synchronized V get(K key) {
        Objects.requireNonNull(key);
        purge();
        Entry<V> entry = entries.get(key);
        if (entry == null) {
            misses++;
            return null;
        }
        hits++;
        touch(key, entry);
        return entry.value;
    }

    @Override
    public void put(K key, V value) {
        write(key, value, defaultTtl, false);
    }

    @Override
    public void put(K key, V value, Duration ttl) {
        write(key, value, CacheBuilder.nanos(ttl), false);
    }

    private synchronized V write(K key, V value, long ttl, boolean onlyIfAbsent) {
        Objects.requireNonNull(key);
        Objects.requireNonNull(value);
        long now = purge();
        Entry<V> entry = entries.get(key);
        if (entry == null) {
            if (entries.size() == capacity) {
                K victim = frequencies == null ? entries.keySet().iterator().next() : frequencies.first();
                discard(victim);
                evictions++;
            }
            entry = new Entry<>();
            entries.put(key, entry);
        } else if (onlyIfAbsent) {
            touch(key, entry);
            return entry.value;
        } else if (entry.deadline != 0) {
            deadlines.remove(entry.deadline, key);
        }

        entry.value = value;
        // Zero means no expiry. Saturate at the clock's relative horizon.
        entry.deadline = ttl == 0 ? 0 : now + Math.min(ttl, Long.MAX_VALUE - now);
        if (ttl != 0) deadlines.add(entry.deadline, key);
        touch(key, entry);
        return value;
    }

    @Override
    public V getOrCompute(K key, Function<? super K, ? extends V> loader) {
        Objects.requireNonNull(loader);
        V current = get(key);
        if (current != null) return current;
        return write(key, loader.apply(key), defaultTtl, true);
    }

    @Override
    public synchronized V remove(K key) {
        Objects.requireNonNull(key);
        purge();
        Entry<V> removed = discard(key);
        return removed == null ? null : removed.value;
    }

    @Override
    public synchronized void clear() {
        purge();
        entries.clear();
        deadlines.clear();
        if (frequencies != null) frequencies.clear();
    }

    @Override
    public synchronized int size() {
        purge();
        return entries.size();
    }

    @Override
    public synchronized CacheStats stats() {
        return new CacheStats(hits, misses, evictions, expirations, size());
    }
}
