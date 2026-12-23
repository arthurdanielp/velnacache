package io.github.arthurdanielp.velnacache;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import static org.junit.jupiter.api.Assertions.*;

class CacheTest {
    private final AtomicLong time = new AtomicLong();
    private final CacheBuilder<Integer, Integer> builder = CacheBuilder.newBuilder();

    @Test
    void defaultsAndIndependentBuilds() {
        var cache = builder.build();
        assertEquals(0, cache.stats().hitRate());
        for (int i = 0; i < 1024; i++) cache.put(i, i);
        assertEquals(0, cache.get(0));
        cache.put(1024, 2);
        assertNull(cache.get(1));
        assertEquals(1024, cache.size());
        assertEquals(0, builder.build().size());
        cache.put(0, 42);
        assertEquals(42, cache.remove(0));
        assertNull(cache.remove(0));
        cache.clear();
        assertEquals(new CacheStats(1, 1, 1, 0, 0), cache.stats());
        assertEquals(0.5, cache.stats().hitRate());
    }

    @ParameterizedTest
    @EnumSource(EvictionPolicy.class)
    void policyOrdersReadsAndWrites(EvictionPolicy policy) {
        var cache = builder.maximumSize(2).evictionPolicy(policy).build();
        cache.put(1, 1);
        cache.put(2, 2);
        cache.get(1);
        cache.get(1);
        cache.put(2, 20);
        cache.put(3, 3);
        assertNull(cache.get(policy == EvictionPolicy.LFU ? 2 : 1));
        cache.clear();
        cache.put(1, 1);
        cache.put(2, 2);
        cache.put(1, 10);
        cache.put(3, 3);
        assertNull(cache.get(policy == EvictionPolicy.FIFO ? 1 : 2));
        assertEquals(2, cache.stats().evictions());
    }

    @ParameterizedTest
    @EnumSource(EvictionPolicy.class)
    void ttlBoundaryReplacementAndCapacity(EvictionPolicy policy) {
        var cache = builder.maximumSize(2).evictionPolicy(policy)
                .expireAfterWrite(Duration.ofNanos(10)).build(time::get);
        cache.put(1, 1);
        cache.put(2, 2, Duration.ofNanos(3));
        time.set(2);
        assertEquals(2, cache.get(2));
        time.set(3);
        cache.put(3, 3);
        assertNull(cache.get(2));
        cache.put(1, 4, Duration.ofNanos(20));
        time.set(13);
        assertEquals(4, cache.get(1));
        assertEquals(new CacheStats(2, 1, 0, 2, 1), cache.stats());
        time.set(23);
        assertNull(cache.remove(1));
        assertEquals(3, cache.stats().expirations());
    }

    @Test
    void clockWrapAndLargeDuration() {
        time.set(Long.MAX_VALUE - 1);
        var cache = builder.build(time::get);
        cache.put(1, 1, Duration.ofNanos(3));
        time.addAndGet(3);
        cache.put(2, 2, Duration.ofNanos(Long.MAX_VALUE));
        assertEquals(2, cache.get(2));
        assertNull(cache.get(1));
    }

    @Test
    void invalidInputsPreserveState() {
        var cache = builder.maximumSize(1).build();
        cache.put(1, 1);
        assertThrows(IllegalArgumentException.class, () -> builder.maximumSize(0));
        assertThrows(IllegalArgumentException.class, () -> builder.maximumSize(-1));
        for (var ttl : List.of(Duration.ZERO, Duration.ofSeconds(-1), Duration.ofDays(200000))) {
            assertThrows(IllegalArgumentException.class, () -> builder.expireAfterWrite(ttl));
            assertThrows(IllegalArgumentException.class, () -> cache.put(1, 2, ttl));
        }
        assertThrows(NullPointerException.class, () -> builder.evictionPolicy(null));
        assertThrows(NullPointerException.class, () -> builder.expireAfterWrite(null));
        assertThrows(NullPointerException.class, () -> cache.put(2, null));
        assertThrows(NullPointerException.class, () -> cache.put(null, 2));
        assertThrows(NullPointerException.class, () -> cache.put(2, 2, null));
        assertThrows(NullPointerException.class, () -> cache.get(null));
        assertThrows(NullPointerException.class, () -> cache.remove(null));
        assertThrows(NullPointerException.class, () -> cache.getOrCompute(1, null));
        assertEquals(1, cache.get(1));
        cache.put(2, 2);
        assertEquals(1, cache.size());
    }

    @Test
    void loadSuccessFailureAndExpiry() {
        var cache = builder.expireAfterWrite(Duration.ofNanos(1)).build(time::get);
        assertThrows(NullPointerException.class, () -> cache.getOrCompute(1, k -> null));
        assertThrows(IllegalStateException.class, () -> cache.getOrCompute(1, k -> {
            throw new IllegalStateException();
        }));
        assertEquals(2, cache.getOrCompute(1, k -> k + 1));
        assertEquals(2, cache.getOrCompute(1, k -> fail()));
        time.incrementAndGet();
        assertEquals(3, cache.getOrCompute(1, k -> 3));
        assertEquals(new CacheStats(1, 4, 0, 1, 1), cache.stats());
    }

    @Test
    @Timeout(10)
    void concurrentWriteWinsDuringLoad() throws Exception {
        var cache = builder.build();
        var started = new CountDownLatch(1);
        var result = new CompletableFuture<Integer>();
        var pool = Executors.newSingleThreadExecutor();
        try {
            var pending = pool.submit(() -> cache.getOrCompute(1, k -> {
                started.countDown();
                return result.join();
            }));
            assertTrue(started.await(3, TimeUnit.SECONDS));
            cache.put(1, 7);
            result.complete(5);
            assertEquals(7, pending.get());
            assertEquals(7, cache.get(1));
        } finally {
            result.complete(5);
            pool.shutdownNow();
        }
    }

    @ParameterizedTest
    @EnumSource(EvictionPolicy.class)
    @Timeout(20)
    void concurrentChurn(EvictionPolicy policy) throws Exception {
        var cache = builder.maximumSize(32).evictionPolicy(policy).build(time::get);
        var pool = Executors.newFixedThreadPool(8);
        var barrier = new CyclicBarrier(8);
        var tasks = new ArrayList<Future<Void>>();
        try {
            for (int i = 0; i < 8; i++) {
                int seed = i;
                tasks.add(pool.submit(() -> {
                    var random = new Random(seed);
                    barrier.await();
                    for (int j = 0; j < 5000; j++) {
                        int key = random.nextInt(80);
                        time.incrementAndGet();
                        switch (j % 4) {
                            case 0 -> cache.put(key, key, Duration.ofNanos(90));
                            case 1 -> cache.remove(key);
                            case 2 -> assertEquals(key, cache.getOrCompute(key, k -> k));
                            default -> cache.get(key);
                        }
                        assertTrue(cache.size() <= 32);
                    }
                    return null;
                }));
            }
            for (var task : tasks) task.get();
            assertEquals(20000, cache.stats().hits() + cache.stats().misses());
            for (int i = 0; i < 80; i++) cache.remove(i);
            assertEquals(0, cache.size());
        } finally {
            pool.shutdownNow();
        }
    }
}
