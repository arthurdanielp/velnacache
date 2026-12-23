package io.github.arthurdanielp.velnacache;

import java.util.LinkedHashSet;
import java.util.TreeMap;

/** Groups keys by deadline or frequency, retaining insertion order within ties. */
final class OrderedIndex<K> {
    private final TreeMap<Long, LinkedHashSet<K>> groups = new TreeMap<>();

    void add(long rank, K key) {
        groups.computeIfAbsent(rank, ignored -> new LinkedHashSet<>()).add(key);
    }

    void remove(long rank, K key) {
        var keys = groups.get(rank);
        keys.remove(key);
        if (keys.isEmpty()) groups.remove(rank);
    }

    boolean due(long now) {
        return !groups.isEmpty() && groups.firstKey() <= now;
    }

    K first() {
        return groups.firstEntry().getValue().iterator().next();
    }

    void clear() {
        groups.clear();
    }
}
