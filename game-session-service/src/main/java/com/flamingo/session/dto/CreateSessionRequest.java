package com.flamingo.session.dto;

import com.flamingo.session.domain.Difficulty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CreateSessionRequest(
    @NotNull Difficulty difficulty,
    @Min(100) @Max(3000) int moveDelayMs
) {}
