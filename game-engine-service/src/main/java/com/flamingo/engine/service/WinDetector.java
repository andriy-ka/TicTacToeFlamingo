package com.flamingo.engine.service;

import org.springframework.stereotype.Component;

import com.flamingo.engine.domain.GameStatus;

@Component
public class WinDetector {

    private static final int BOARD_SIZE = 3;
    private static final char EMPTY_CELL = ' ';
    private static final char PLAYER_X = 'X';

    public GameStatus detect(char[][] board) {
        for (int line = 0; line < BOARD_SIZE; line++) {
            if (line(board[line][0], board[line][1], board[line][2])) return winner(board[line][0]);
            if (line(board[0][line], board[1][line], board[2][line])) return winner(board[0][line]);
        }
        if (line(board[0][0], board[1][1], board[2][2])) return winner(board[0][0]);
        if (line(board[0][2], board[1][1], board[2][0])) return winner(board[0][2]);

        for (char[] row : board) {
            for (char cell : row) {
                if (cell == EMPTY_CELL) return GameStatus.IN_PROGRESS;
            }
        }
        return GameStatus.DRAW;
    }

    private boolean line(char a, char b, char c) {
        return a != EMPTY_CELL && a == b && b == c;
    }

    private GameStatus winner(char player) {
        return player == PLAYER_X ? GameStatus.X_WINS : GameStatus.O_WINS;
    }
}
