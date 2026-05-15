package com.flamingo.engine.dto;

import com.flamingo.engine.domain.GameStatus;

public record GameStateResponse(
    String gameId,
    String[][] board,
    GameStatus status,
    Character currentPlayer,
    Character winner
) {}
