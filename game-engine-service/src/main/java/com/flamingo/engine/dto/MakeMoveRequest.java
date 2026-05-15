package com.flamingo.engine.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record MakeMoveRequest(
    @NotNull Character player,
    @Min(0) @Max(2) int row,
    @Min(0) @Max(2) int col
) {}
