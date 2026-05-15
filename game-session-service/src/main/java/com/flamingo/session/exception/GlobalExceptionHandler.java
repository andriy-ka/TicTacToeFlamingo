package com.flamingo.session.exception;

import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.flamingo.session.dto.ErrorResponse;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final int STATUS_NOT_FOUND = HttpStatus.NOT_FOUND.value();
    private static final int STATUS_CONFLICT = HttpStatus.CONFLICT.value();
    private static final int STATUS_TOO_MANY_REQUESTS = HttpStatus.TOO_MANY_REQUESTS.value();
    private static final int STATUS_SERVICE_UNAVAILABLE = HttpStatus.SERVICE_UNAVAILABLE.value();

    @ExceptionHandler(SessionNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(SessionNotFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(new ErrorResponse(Instant.now(), STATUS_NOT_FOUND, e.getMessage()));
    }

    @ExceptionHandler(SessionAlreadyRunningException.class)
    public ResponseEntity<ErrorResponse> handleAlreadyRunning(SessionAlreadyRunningException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(new ErrorResponse(Instant.now(), STATUS_CONFLICT, e.getMessage()));
    }

    @ExceptionHandler(RateLimitExceededException.class)
    public ResponseEntity<ErrorResponse> handleRateLimit(RateLimitExceededException e) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
            .body(new ErrorResponse(Instant.now(), STATUS_TOO_MANY_REQUESTS, e.getMessage()));
    }

    @ExceptionHandler(SimulationCapacityExceededException.class)
    public ResponseEntity<ErrorResponse> handleSimulationCapacity(SimulationCapacityExceededException e) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(new ErrorResponse(Instant.now(), STATUS_SERVICE_UNAVAILABLE, e.getMessage()));
    }

    @ExceptionHandler(SseCapacityExceededException.class)
    public ResponseEntity<ErrorResponse> handleSseCapacity(SseCapacityExceededException e) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(new ErrorResponse(Instant.now(), STATUS_SERVICE_UNAVAILABLE, e.getMessage()));
    }
}
