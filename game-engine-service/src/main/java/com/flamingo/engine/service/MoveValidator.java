package com.flamingo.engine.service;

import com.flamingo.engine.domain.GameStatus;
import com.flamingo.engine.exception.GameAlreadyOverException;
import com.flamingo.engine.exception.InvalidMoveException;
import org.springframework.stereotype.Component;

@Component
public class MoveValidator {

    public void validate(char[][] board, GameStatus status, char player, int row, int col) {
        if (status != GameStatus.IN_PROGRESS) {
            throw new GameAlreadyOverException("game");
        }
        if (row < 0 || row > 2 || col < 0 || col > 2) {
            throw new InvalidMoveException(
                "Position (" + row + "," + col + ") is out of bounds");
        }
        if (board[row][col] != ' ') {
            throw new InvalidMoveException(
                "Cell (" + row + "," + col + ") is already occupied");
        }
    }
}
