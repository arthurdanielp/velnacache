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
        if (!names.stats().equals(new CacheStats(1, 1, 0, 0, 1))) {
            throw new AssertionError(names.stats());
        }
    }
}
