package com.flamingo.session.dto;

import com.flamingo.session.domain.GameStatus;

public record SseGameOverEvent(GameStatus status, Character winner,
                                int totalMoves, String[][] board) {}
