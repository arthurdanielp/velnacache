package io.github.arthurdanielp.velnacache;

import java.time.Duration;
import java.util.function.Function;

/**
 * Thread-safe, bounded cache. Null arguments and null loader results are rejected.
 * Keys must retain stable equality and hash codes while stored.
 * @param <K> key type
 * @param <V> value type
 */
public interface Cache<K, V> {
    /**
     * Reads a live mapping and records a hit or miss.
     * @param key lookup key
     * @return the value or null on a miss
     */
    V get(K key);

    /**
     * Inserts or replaces a mapping, restarting the configured default lifetime.
     * @param key mapping key
     * @param value new value
     */
    void put(K key, V value);

    /**
     * Inserts or replaces a mapping with its own lifetime.
     * @param key mapping key
     * @param value new value
     * @param ttl positive lifetime representable in nanoseconds
     * @throws IllegalArgumentException for an invalid duration
     */
    void put(K key, V value, Duration ttl);

    /**
     * Loads on a miss outside the cache lock. Concurrent calls may duplicate work.
     * On completion a live mapping takes precedence, otherwise the result is stored
     * with the default lifetime. Only the initial lookup counts towards statistics.
     * @param key lookup key
     * @param loader computation whose exceptions propagate to the caller
     * @return the existing or newly installed value
     */
    V getOrCompute(K key, Function<? super K, ? extends V> loader);

    /**
     * Deletes a mapping without affecting lookup statistics.
     * @param key mapping key
     * @return the previous live value or null
     */
    V remove(K key);

    /** Removes all mappings and preserves cumulative counters. */
    void clear();

    /**
     * Counts live mappings.
     * @return current live size
     */
    int size();

    /**
     * Captures counters and size under the same lock.
     * @return immutable snapshot
     */
    CacheStats stats();
}
