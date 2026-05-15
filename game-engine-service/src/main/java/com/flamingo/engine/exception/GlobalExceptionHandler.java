package com.flamingo.engine.exception;

import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.flamingo.engine.dto.ErrorResponse;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final int STATUS_NOT_FOUND = HttpStatus.NOT_FOUND.value();
    private static final int STATUS_BAD_REQUEST = HttpStatus.BAD_REQUEST.value();
    private static final int STATUS_CONFLICT = HttpStatus.CONFLICT.value();

    @ExceptionHandler(GameNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(GameNotFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(new ErrorResponse(Instant.now(), STATUS_NOT_FOUND, e.getMessage()));
    }

    @ExceptionHandler(InvalidMoveException.class)
    public ResponseEntity<ErrorResponse> handleInvalidMove(InvalidMoveException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(new ErrorResponse(Instant.now(), STATUS_BAD_REQUEST, e.getMessage()));
    }

    @ExceptionHandler(GameAlreadyOverException.class)
    public ResponseEntity<ErrorResponse> handleGameOver(GameAlreadyOverException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(new ErrorResponse(Instant.now(), STATUS_CONFLICT, e.getMessage()));
    }
}
