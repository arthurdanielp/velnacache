package io.github.arthurdanielp.velnacache.bench;

import io.github.arthurdanielp.velnacache.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import org.openjdk.jmh.annotations.*;

@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(2)
@State(Scope.Benchmark)
public class CacheBenchmark {
    @Param({"1024", "65536"})
    public int capacity;

    @Param({"FIFO", "LRU", "LFU"})
    public EvictionPolicy policy;

    private Cache<Integer, Integer> cache;
    private int cursor;

    @Setup(Level.Iteration)
    public void prepare() {
        cache = CacheBuilder.<Integer, Integer>newBuilder()
                .maximumSize(capacity).evictionPolicy(policy).build();
        for (int i = 0; i < capacity; i++) cache.put(i, i);
        cursor = capacity;
    }

    @Benchmark
    public void insert() {
        int key = cursor++;
        cache.put(key, key);
    }

    @Benchmark
    public Integer lookup() {
        return cache.get(cursor++ & (capacity - 1));
    }

    @Benchmark
    @BenchmarkMode(Mode.SingleShotTime)
    @OutputTimeUnit(TimeUnit.NANOSECONDS)
    @OperationsPerInvocation(512)
    @Warmup(iterations = 10)
    @Measurement(iterations = 30)
    public int remove() {
        int sum = 0;
        for (int i = 0; i < 512; i++) sum += cache.remove(i);
        return sum;
    }

    @Benchmark
    @Threads(4)
    public Integer concurrent() {
        int key = ThreadLocalRandom.current().nextInt(capacity);
        if (ThreadLocalRandom.current().nextInt(4) == 0) cache.put(key, key);
        return cache.get(key);
    }
}
