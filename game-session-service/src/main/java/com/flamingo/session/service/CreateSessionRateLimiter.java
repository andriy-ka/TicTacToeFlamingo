package com.flamingo.session.service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.flamingo.session.exception.RateLimitExceededException;

/**
 * Per-key fixed-window rate limiter (in-memory). Used to cap
 * POST /sessions per remote IP so a single client can't fill the
 * database / engine with unbounded session creation.
 *
 * Trade-offs: this is process-local, so behind a load balancer each
 * instance enforces independently. Fine for the current single-instance
 * deployment; swap for a Redis-backed bucket for multi-instance.
 */
@Component
public class CreateSessionRateLimiter {

    private static final long WINDOW_MS = 60_000L;
    private static final String MAX_PER_MINUTE_PROPERTY = "${sessions.create.max-per-minute:30}";
    private static final String MAX_TRACKED_KEYS_PROPERTY = "${sessions.create.max-tracked-keys:10000}";

    private final long maxPerWindow;
    private final int maxTrackedKeys;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    public CreateSessionRateLimiter(@Value(MAX_PER_MINUTE_PROPERTY) long maxPerMinute,
                                    @Value(MAX_TRACKED_KEYS_PROPERTY) int maxTrackedKeys) {
        this.maxPerWindow = maxPerMinute;
        this.maxTrackedKeys = maxTrackedKeys;
    }

    public void checkAllowed(String key) {
        if (!tryAcquire(key)) {
            throw new RateLimitExceededException();
        }
    }

    boolean tryAcquire(String key) {
        long now = System.currentTimeMillis();
        if (windows.size() > maxTrackedKeys) evictStale(now);

        Window window = windows.computeIfAbsent(key, k -> new Window(now));
        synchronized (window) {
            if (now - window.startMs >= WINDOW_MS) {
                window.startMs = now;
                window.count = 0;
            }
            if (window.count >= maxPerWindow) return false;
            window.count++;
            return true;
        }
    }

    private void evictStale(long now) {
        windows.entrySet().removeIf(e -> now - e.getValue().startMs >= WINDOW_MS);
    }

    private static final class Window {
        long startMs;
        long count;
        Window(long startMs) { this.startMs = startMs; }
    }
}
