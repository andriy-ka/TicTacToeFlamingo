package com.flamingo.session.dto;

import java.time.Instant;

public record ErrorResponse(Instant timestamp, int status, String message) {}
