package com.flamingo.engine.dto;

import java.time.Instant;

public record ErrorResponse(Instant timestamp, int status, String message) {}
