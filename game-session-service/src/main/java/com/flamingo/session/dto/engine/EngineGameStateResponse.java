package com.flamingo.session.dto.engine;

import com.flamingo.session.domain.GameStatus;

public record EngineGameStateResponse(
    String gameId, String[][] board, GameStatus status,
    Character currentPlayer, Character winner
) {}
