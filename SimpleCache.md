# Code Review: SimpleCache

You are reviewing the following code submitted as part of a task to implement an item cache in a highly concurrent application. The anticipated load includes: thousands of reads per second, hundreds of writes per second, tens of concurrent threads.
Your objective is to identify and explain the issues in the implementation that must be addressed before deploying the code to production. Please provide a clear explanation of each issue and its potential impact on production behaviour.

```java
import java.util.concurrent.ConcurrentHashMap;

public class SimpleCache<K, V> {
    private final ConcurrentHashMap<K, CacheEntry<V>> cache = new ConcurrentHashMap<>();
    private final long ttlMs = 60000; // 1 minute

    public static class CacheEntry<V> {
        private final V value;
        private final long timestamp;

        public CacheEntry(V value, long timestamp) {
            this.value = value;
            this.timestamp = timestamp;
        }

        public V getValue() {
            return value;
        }

        public long getTimestamp() {
            return timestamp;
        }
    }

    public void put(K key, V value) {
        cache.put(key, new CacheEntry<>(value, System.currentTimeMillis()));
    }

    public V get(K key) {
        CacheEntry<V> entry = cache.get(key);
        if (entry != null) {
            if (System.currentTimeMillis() - entry.getTimestamp() < ttlMs) {
                return entry.getValue();
            }
        }
        return null;
    }

    public int size() {
        return cache.size();
    }
}
```

---

## Code Review

1. **Expired entries are never removed from the map.**  
   When `get()` finds an entry past TTL, it returns `null` but the mapping is left in `ConcurrentHashMap`. Under thousands of reads/sec and hundreds of writes/sec, the map will grow without bound (memory leak). Impact: eventual `OutOfMemoryError` and degraded performance as the map grows.

2. **No eviction policy or size limit.**  
   The cache can grow indefinitely. With high write rate and no cleanup, memory usage is unbounded. Impact: same as above; production caches typically need a maximum size and/or proactive eviction (e.g. time-based cleanup).

3. **`size()` includes expired entries.**  
   `size()` returns `cache.size()`, so expired-but-still-present entries are counted. Callers (monitoring, capacity decisions) get a misleading metric. Impact: incorrect observability and potentially wrong scaling or alerting.

4. **Potential stale reads due to non-atomic check-then-use.**  
   Between the TTL check in `get()` and the use of `entry.getValue()`, the entry is not modified, so for a single entry there is no correctness bug. However, the pattern of “get entry, check condition, then use” is fragile if the design is extended. For the current code, the main concurrency issue is that another thread could overwrite the entry between the TTL check and the return; the returned value is still valid, so this is a minor point. More important: the lack of removal of expired entries (see #1) is the dominant issue.

5. **TTL is fixed at 60 seconds and not configurable.**  
   `ttlMs` is a final field. Different use cases may need different TTLs. Impact: inflexibility; to change TTL the code must be changed and redeployed.

6. **No `null` key/value handling.**  
   `ConcurrentHashMap` allows one null key and null values (in Java 8+). Here, `put(key, value)` with `value == null` stores a `CacheEntry` wrapping null; `get()` would return null, which is indistinguishable from “key missing” or “expired”. Impact: ambiguous API and potential bugs if callers rely on “null means absent.”

7. **Wall-clock dependency for TTL.**  
   TTL is based on `System.currentTimeMillis()`. If the system clock is adjusted (e.g. NTP backward), entries can appear to live longer or shorter than intended. Impact: in environments with clock skew or adjustments, cache behaviour becomes unpredictable.

8. **No way to remove or invalidate entries.**  
   There is no `remove(key)` or `clear()`. To invalidate a key, the only option is to overwrite with a new value. Impact: limits cache invalidation strategies and complicates scenarios where entries must be withdrawn (e.g. on external events).

9. **CacheEntry is not protected from mutation of mutable V.**  
   If `V` is mutable, callers can modify the object returned by `get()`, effectively changing the cached value. Impact: subtle bugs and non-thread-safe behaviour if shared instances are modified by multiple threads.

10. **High read contention on the same key is acceptable, but no read-through or loading.**  
    Under high read rate, many threads may call `get()` for the same key. `ConcurrentHashMap.get()` is lock-free and scales well, so contention is fine. However, there is no pattern for loading or refreshing values (e.g. `getOrLoad`), which is often needed in production caches. Impact: application code must implement loading logic and possibly stampede control elsewhere.

---

**Summary:** The most critical issues for production are unbounded growth due to never removing expired entries (#1) and the lack of a size bound or eviction policy (#2). Addressing expiration (e.g. lazy removal in `get()` and/or a periodic cleanup task) and adding a maximum size or explicit eviction are necessary before deployment under the stated load.
