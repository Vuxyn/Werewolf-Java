package util;

import static org.junit.jupiter.api.Assertions.*;

import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class AuthRateLimiterTest {

    @Test
    void blocksAfterMaxFailuresAndRecoversAfterBlockDuration() {
        AtomicLong now = new AtomicLong(10_000L);
        AuthRateLimiter limiter = new AuthRateLimiter(3, 60_000L, 30_000L, now::get);

        assertFalse(limiter.isBlocked("ip:127.0.0.1"));
        limiter.recordFailure("ip:127.0.0.1");
        limiter.recordFailure("ip:127.0.0.1");
        assertFalse(limiter.isBlocked("ip:127.0.0.1"));

        limiter.recordFailure("ip:127.0.0.1");
        assertTrue(limiter.isBlocked("ip:127.0.0.1"));
        assertEquals(30L, limiter.remainingBlockSeconds("ip:127.0.0.1"));

        now.addAndGet(31_000L);
        assertFalse(limiter.isBlocked("ip:127.0.0.1"));
    }

    @Test
    void successClearsPriorFailures() {
        AtomicLong now = new AtomicLong(5_000L);
        AuthRateLimiter limiter = new AuthRateLimiter(2, 60_000L, 30_000L, now::get);

        limiter.recordFailure("user:alice");
        limiter.recordSuccess("user:alice");
        limiter.recordFailure("user:alice");
        assertFalse(limiter.isBlocked("user:alice"));
    }
}
