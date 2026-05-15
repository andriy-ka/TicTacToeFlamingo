package com.flamingo.session.exception;

public class SseCapacityExceededException extends RuntimeException {
    public SseCapacityExceededException() {
        super("SSE capacity exceeded — too many concurrent streams");
    }
}
