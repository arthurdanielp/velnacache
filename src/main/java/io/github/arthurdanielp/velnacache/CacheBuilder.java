package io.github.arthurdanielp.velnacache;

import java.time.Duration;
import java.util.Objects;
import java.util.function.LongSupplier;

/**
 * Mutable configuration. Configure on one thread and share the built cache.
 * @param <K> key type
 * @param <V> value type
 */
public final class CacheBuilder<K, V> {
    private int capacity = 1024;
    private long ttl;
    private EvictionPolicy policy = EvictionPolicy.LRU;

    private CacheBuilder() {}

    /**
     * Starts with LRU, 1024 entries and no expiry.
     * @param <K> key type
     * @param <V> value type
     * @return a new builder
     */
    public static <K, V> CacheBuilder<K, V> newBuilder() {
        return new CacheBuilder<>();
    }

    /**
     * Sets the entry limit.
     * @param limit maximum number of live mappings
     * @return this builder
     * @throws IllegalArgumentException if the limit is less than one
     */
    public CacheBuilder<K, V> maximumSize(int limit) {
        if (limit < 1) throw new IllegalArgumentException("maximumSize must be positive");
        capacity = limit;
        return this;
    }

    /**
     * Sets the lifetime after each default write. Reads never extend it.
     * @param duration positive lifetime representable in nanoseconds
     * @return this builder
     * @throws IllegalArgumentException for an invalid duration
     */
    public CacheBuilder<K, V> expireAfterWrite(Duration duration) {
        ttl = nanos(duration);
        return this;
    }

    static long nanos(Duration duration) {
        try {
            long nanos = duration.toNanos();
            if (nanos > 0) return nanos;
        } catch (ArithmeticException overflow) {
            throw new IllegalArgumentException("TTL exceeds nanosecond range", overflow);
        }
        throw new IllegalArgumentException("TTL must be positive");
    }

    /**
     * Selects capacity eviction order.
     * @param policy non-null policy
     * @return this builder
     */
    public CacheBuilder<K, V> evictionPolicy(EvictionPolicy policy) {
        this.policy = Objects.requireNonNull(policy);
        return this;
    }

    /**
     * Creates an independent cache using a monotonic clock.
     * @return empty cache
     */
    public Cache<K, V> build() {
        return build(System::nanoTime);
    }

    Cache<K, V> build(LongSupplier clock) {
        return new LocalCache<>(capacity, ttl, policy, clock);
    }
}
