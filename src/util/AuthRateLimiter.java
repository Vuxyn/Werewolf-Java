package util;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

public class AuthRateLimiter {

    private final int maxAttempts;
    private final long windowMillis;
    private final long blockMillis;
    private final LongSupplier clock;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();

    public AuthRateLimiter() {
        this(
            AppConfig.getAuthRateLimitMaxAttempts(),
            AppConfig.getAuthRateLimitWindowSeconds() * 1000L,
            AppConfig.getAuthRateLimitBlockSeconds() * 1000L,
            System::currentTimeMillis
        );
    }

    public AuthRateLimiter(int maxAttempts, long windowMillis, long blockMillis) {
        this(maxAttempts, windowMillis, blockMillis, System::currentTimeMillis);
    }

    public AuthRateLimiter(int maxAttempts, long windowMillis, long blockMillis, LongSupplier clock) {
        this.maxAttempts = Math.max(1, maxAttempts);
        this.windowMillis = Math.max(1000L, windowMillis);
        this.blockMillis = Math.max(1000L, blockMillis);
        this.clock = clock == null ? System::currentTimeMillis : clock;
    }

    public boolean isBlocked(String key) {
        if (key == null || key.trim().isEmpty()) {
            return false;
        }
        Bucket bucket = buckets.get(normalize(key));
        if (bucket == null) {
            return false;
        }
        long now = clock.getAsLong();
        synchronized (bucket) {
            prune(bucket, now);
            return bucket.blockedUntil > now;
        }
    }

    public long remainingBlockSeconds(String key) {
        if (key == null || key.trim().isEmpty()) {
            return 0;
        }
        Bucket bucket = buckets.get(normalize(key));
        if (bucket == null) {
            return 0;
        }
        long now = clock.getAsLong();
        synchronized (bucket) {
            long remainingMs = bucket.blockedUntil - now;
            return remainingMs <= 0 ? 0 : (remainingMs + 999L) / 1000L;
        }
    }

    public void recordFailure(String key) {
        if (key == null || key.trim().isEmpty()) {
            return;
        }
        long now = clock.getAsLong();
        Bucket bucket = buckets.computeIfAbsent(normalize(key), k -> new Bucket());
        synchronized (bucket) {
            prune(bucket, now);
            bucket.failures.addLast(now);
            if (bucket.failures.size() >= maxAttempts) {
                bucket.blockedUntil = now + blockMillis;
                bucket.failures.clear();
            }
        }
    }

    public void recordSuccess(String key) {
        if (key == null || key.trim().isEmpty()) {
            return;
        }
        buckets.remove(normalize(key));
    }

    public void clear() {
        buckets.clear();
    }

    private void prune(Bucket bucket, long now) {
        long cutoff = now - windowMillis;
        while (!bucket.failures.isEmpty() && bucket.failures.peekFirst() < cutoff) {
            bucket.failures.removeFirst();
        }
    }

    private static String normalize(String key) {
        return key.trim().toLowerCase();
    }

    private static final class Bucket {
        private final Deque<Long> failures = new ArrayDeque<>();
        private long blockedUntil;
    }
}
