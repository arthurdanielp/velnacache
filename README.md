# VelnaCache

[![CI](https://github.com/arthurdanielp/velnacache/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/arthurdanielp/velnacache/actions/workflows/ci.yml)
[![Java 17+](https://img.shields.io/badge/Java-17%2B-165A85)](https://openjdk.org/projects/jdk/17/)
[![Maven](https://img.shields.io/badge/Maven-3.9.11-87405B)](.mvn/wrapper/maven-wrapper.properties)
[![MIT](https://img.shields.io/badge/License-MIT-32735B)](LICENSE)

**English** · [Português brasileiro](README.pt-BR.md)

VelnaCache keeps reusable results in one JVM. Avoid repeated lookups or computations, bound the number of entries and control how long each value remains usable. The library is thread-safe and has no runtime dependencies.

## VelnaCache Server

For HTTP access from Java or other languages, run [VelnaCache Server](https://github.com/arthurdanielp/velnacache-server). It uses this library to store JSON in memory and includes a Docker image and Swagger UI.

## Local installation

Set `JAVA_HOME` to a JDK 17 or later. The Maven Wrapper downloads Maven on first use. In PowerShell replace `./mvnw` with `.\mvnw.cmd`. With Maven installed, run `mvn install` from the project root. Version 0.1.0 has not been published to Maven Central.

```sh
git clone https://github.com/arthurdanielp/velnacache.git
cd velnacache
./mvnw clean install
```

Add this to the consuming project’s `dependencies` section.

```xml
<dependency>
  <groupId>io.github.arthurdanielp</groupId>
  <artifactId>velnacache</artifactId>
  <version>0.1.0</version>
</dependency>
```

## Quick start

The default cache uses LRU, holds up to 1,024 entries and has no expiration.

```java
var cache = CacheBuilder.<String, String>newBuilder().build();
cache.put("user:1", "Arthur");
String name = cache.get("user:1");
cache.remove("user:1");
```

The [standalone example](examples/Example.java) gives one user a shorter TTL and loads another on demand.

```java
import io.github.arthurdanielp.velnacache.*;
import java.time.Duration;
import java.util.Map;

public class Example {
    public static void main(String[] args) {
        var directory = Map.of("user:1", "Arthur", "user:2", "Ana");
        Cache<String, String> names = CacheBuilder.<String, String>newBuilder()
                .maximumSize(1000)
                .expireAfterWrite(Duration.ofMinutes(5))
                .evictionPolicy(EvictionPolicy.LRU)
                .build();

        names.put("user:1", "Arthur", Duration.ofSeconds(30));
        System.out.println(names.get("user:1"));
        System.out.println(names.getOrCompute("user:2", directory::get));
        names.remove("user:1");
        System.out.println(names.stats());
    }
}
```

```sh
java -cp target/velnacache-0.1.0.jar examples/Example.java
```

## Choosing an eviction policy

A new key first reclaims expired entries. If the cache is still full, the policy selects a victim.

| Policy | Victim | Effect of replacing a value |
| --- | --- | --- |
| FIFO | Earliest insertion | Keeps the original position |
| LRU | Least recently read or written | Becomes most recent |
| LFU | Fewest accesses, least recent on ties | Adds one access |

LFU counts insertion as one access and has no frequency decay. FIFO and LRU use an ordered hash map with average constant-time operations without TTL. LFU tracks frequency groups in a tree. Changing a group or deadline costs O(log n).

## Expiration and statistics

- `expireAfterWrite` starts a new lifetime on each write. `put(k, v, ttl)` overrides it for that write only. A normal overwrite restores the default. Reads never refresh the TTL.
- Entries expire at their deadline on a monotonic clock. The next operation, including `size()` or `stats()`, removes all expired mappings. Idle caches can retain expired references. There is no worker to shut down.
- `get` and `remove` return `null` for absent keys. Null arguments or loader results throw `NullPointerException`. Nonpositive capacities or lifetimes and durations exceeding a `long` in nanoseconds throw `IllegalArgumentException`.
- `stats()` snapshots hits, misses, capacity evictions, expirations and live size. `hitRate()` is the fraction of hits or zero before any lookup. `clear()` preserves counters. Explicit removals do not count as evictions.

## Concurrency and limits

Share the cache after construction. One lock per instance protects mappings, indexes and counters. Contention can delay callers, especially when many entries expire together. Capacity bounds key count only. Values are shared references. Keep key `hashCode` and `equals` stable.

`getOrCompute` counts only the initial lookup. On a miss it computes outside the lock and checks again before storing. A live mapping wins. Concurrent loads may duplicate work and pending computations can repopulate the cache after `remove` or `clear`. Use repeatable loaders. Exceptions propagate without caching a result.

## Tests and benchmarks

```sh
./mvnw test
./mvnw clean install
./mvnw -f benchmarks/pom.xml clean package
java -jar benchmarks/target/benchmarks.jar -wi 1 -i 1 -w 100ms -r 100ms -f 1 -foe true
java -jar benchmarks/target/benchmarks.jar -rf json -rff target/jmh.json
```

The first Java command runs a smoke test. Use the last for measurements with two JVM forks per scenario. JMH covers all policies at 1,024 and 65,536 entries. It measures insertion with eviction, lookup hits, batches of 512 removals and four threads sharing a cache with an extra write on about one in four lookups. Removal reports nanoseconds per operation. Other scenarios report operations per second. Record hardware, OS and JVM details with results.

Maven writes binary, source and JavaDoc archives to `target/`. Tests use a controlled clock and a reference model with fixed seeds.

## Roadmap and contributions

Future work includes profiling expiration bursts and measuring lock contention at higher thread counts. Read the [contribution guide](CONTRIBUTING.md), [code of conduct](CODE_OF_CONDUCT.md) and [security policy](SECURITY.md).

[Changelog](CHANGELOG.md) · [MIT license](LICENSE)
