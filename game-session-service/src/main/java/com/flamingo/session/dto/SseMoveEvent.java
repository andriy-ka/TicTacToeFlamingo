package com.flamingo.session.dto;

import com.flamingo.session.domain.GameStatus;

public record SseMoveEvent(int moveNumber, char player, int row, int col,
                            String[][] board, GameStatus status) {}
