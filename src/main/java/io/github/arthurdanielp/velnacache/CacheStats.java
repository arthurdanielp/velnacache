package io.github.arthurdanielp.velnacache;

/**
 * Immutable snapshot since cache creation.
 * @param hits successful lookups
 * @param misses absent or expired lookups
 * @param evictions removals due to capacity
 * @param expirations removals due to expiry
 * @param size live mappings
 */
public record CacheStats(long hits, long misses, long evictions, long expirations, int size) {
    /**
     * Computes the fraction of successful lookups.
     * @return hit ratio, or zero before the first lookup
     */
    public double hitRate() {
        double total = (double) hits + misses;
        return total == 0 ? 0 : hits / total;
    }
}
