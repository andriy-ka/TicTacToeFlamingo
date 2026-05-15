package com.flamingo.session.service;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.flamingo.session.exception.SseCapacityExceededException;

@Component
public class SseEmitterRegistry {

    private static final long SSE_TIMEOUT_MS = 300_000L;
    private static final String SSE_MAX_CONCURRENT_PROPERTY = "${sse.max-concurrent-emitters:100}";

    private final ConcurrentHashMap<String, Slot> emitters = new ConcurrentHashMap<>();
    private final Semaphore slots;

    public SseEmitterRegistry(@Value(SSE_MAX_CONCURRENT_PROPERTY) int maxConcurrentEmitters) {
        this.slots = new Semaphore(maxConcurrentEmitters);
    }

    public SseEmitter register(String sessionId) {
        // Replace any existing emitter for this session (the prior stream
        // request is treated as orphaned; release its slot first).
        Slot previous = emitters.remove(sessionId);
        if (previous != null) {
            previous.releaseOnce();
            try { previous.emitter.complete(); } catch (Exception ignored) {}
        }

        if (!slots.tryAcquire()) {
            throw new SseCapacityExceededException();
        }

        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        Slot slot = new Slot(emitter);
        emitters.put(sessionId, slot);

        emitter.onCompletion(() -> cleanup(sessionId, slot));
        emitter.onTimeout(()    -> cleanup(sessionId, slot));
        emitter.onError(e       -> cleanup(sessionId, slot));
        return emitter;
    }

    public void send(String sessionId, String eventName, Object data) {
        Slot slot = emitters.get(sessionId);
        if (slot == null) return;
        try {
            slot.emitter.send(SseEmitter.event()
                    .name(eventName)
                    .data(data, MediaType.APPLICATION_JSON));
        } catch (IOException e) {
            // Client disconnected — drop the emitter and free the slot.
            if (emitters.remove(sessionId, slot)) {
                slot.releaseOnce();
            }
        }
    }

    public void complete(String sessionId) {
        Slot slot = emitters.remove(sessionId);
        if (slot != null) slot.emitter.complete();
        // onCompletion → cleanup() handles the semaphore release.
    }

    public void completeWithError(String sessionId, Throwable t) {
        Slot slot = emitters.remove(sessionId);
        if (slot != null) slot.emitter.completeWithError(t);
        // onError → cleanup() handles the semaphore release.
    }

    private void cleanup(String sessionId, Slot slot) {
        emitters.remove(sessionId, slot);
        slot.releaseOnce();
    }

    /**
     * Wraps an emitter with a one-shot semaphore release. Both the explicit
     * map removal and the emitter's terminal callback can fire on the same
     * slot; the AtomicBoolean ensures the slot is freed exactly once.
     */
    private final class Slot {
        final SseEmitter emitter;
        private final AtomicBoolean released = new AtomicBoolean(false);

        Slot(SseEmitter emitter) { this.emitter = emitter; }

        void releaseOnce() {
            if (released.compareAndSet(false, true)) {
                slots.release();
            }
        }
    }
}
