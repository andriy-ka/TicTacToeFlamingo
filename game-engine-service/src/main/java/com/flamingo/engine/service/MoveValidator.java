package com.flamingo.engine.service;

import org.springframework.stereotype.Component;

import com.flamingo.engine.domain.GameStatus;
import com.flamingo.engine.exception.GameAlreadyOverException;
import com.flamingo.engine.exception.InvalidMoveException;

@Component
public class MoveValidator {

    private static final int MIN_INDEX = 0;
    private static final int MAX_INDEX = 2;
    private static final char EMPTY_CELL = ' ';

    public void validate(char[][] board, GameStatus status, char player, int row, int col) {
        if (status != GameStatus.IN_PROGRESS) {
            throw new GameAlreadyOverException("game");
        }
        if (row < MIN_INDEX || row > MAX_INDEX || col < MIN_INDEX || col > MAX_INDEX) {
            throw new InvalidMoveException(
                "Position (" + row + "," + col + ") is out of bounds");
        }
        if (board[row][col] != EMPTY_CELL) {
            throw new InvalidMoveException(
                "Cell (" + row + "," + col + ") is already occupied");
        }
    }
}
