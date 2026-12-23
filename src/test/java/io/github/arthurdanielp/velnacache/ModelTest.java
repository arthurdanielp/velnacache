package io.github.arthurdanielp.velnacache;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import static org.junit.jupiter.api.Assertions.*;

/** Compare against a scan-based reference with no ordering or expiry indexes. */
class ModelTest {
    private record Row(int value, long expires, int inserted, int last, int count) {}

    @ParameterizedTest
    @EnumSource(EvictionPolicy.class)
    void randomizedTrace(EvictionPolicy policy) {
        var time = new AtomicLong();
        var cache = CacheBuilder.<Integer, Integer>newBuilder()
                .maximumSize(7).evictionPolicy(policy).build(time::get);
        var model = new HashMap<Integer, Row>();
        Comparator<Row> order = switch (policy) {
            case FIFO -> Comparator.comparingInt(Row::inserted);
            case LRU -> Comparator.comparingInt(Row::last);
            case LFU -> Comparator.comparingInt(Row::count).thenComparingInt(Row::last);
        };
        int hits = 0, misses = 0, expired = 0, evicted = 0;
        var random = new Random(37);
        for (int i = 0; i < 20000; i++) {
            long now = time.addAndGet(random.nextInt(2));
            int before = model.size();
            model.values().removeIf(row -> row.expires <= now);
            expired += before - model.size();
            int key = random.nextInt(14);
            Row old = model.get(key);
            Integer value = old == null ? null : old.value;
            switch (random.nextInt(50)) {
                case 0 -> {
                    cache.clear();
                    model.clear();
                }
                case 1, 2, 3, 4, 5 -> {
                    assertEquals(value, cache.remove(key));
                    model.remove(key);
                }
                default -> {
                    if (random.nextBoolean()) {
                        assertEquals(value, cache.get(key));
                        if (old == null) {
                            misses++;
                        } else {
                            hits++;
                            model.put(key, new Row(value, old.expires, old.inserted, i, old.count + 1));
                        }
                    } else {
                        int ttl = random.nextInt(32);
                        if (ttl == 0) cache.put(key, i);
                        else cache.put(key, i, Duration.ofNanos(ttl));
                        if (old == null && model.size() == 7) {
                            model.values().remove(Collections.min(model.values(), order));
                            evicted++;
                        }
                        model.put(key, new Row(i, ttl == 0 ? Long.MAX_VALUE : now + ttl,
                                old == null ? i : old.inserted, i, old == null ? 1 : old.count + 1));
                    }
                }
            }
            assertEquals(new CacheStats(hits, misses, evicted, expired, model.size()), cache.stats());
        }
    }
}
