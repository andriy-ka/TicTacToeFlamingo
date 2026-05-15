package com.flamingo.engine.service;

import com.flamingo.engine.domain.GameStatus;
import org.springframework.stereotype.Component;

@Component
public class WinDetector {

    public GameStatus detect(char[][] board) {
        for (int i = 0; i < 3; i++) {
            if (line(board[i][0], board[i][1], board[i][2])) return winner(board[i][0]);
            if (line(board[0][i], board[1][i], board[2][i])) return winner(board[0][i]);
        }
        if (line(board[0][0], board[1][1], board[2][2])) return winner(board[0][0]);
        if (line(board[0][2], board[1][1], board[2][0])) return winner(board[0][2]);

        for (char[] row : board) {
            for (char c : row) {
                if (c == ' ') return GameStatus.IN_PROGRESS;
            }
        }
        return GameStatus.DRAW;
    }

    private boolean line(char a, char b, char c) {
        return a != ' ' && a == b && b == c;
    }

    private GameStatus winner(char player) {
        return player == 'X' ? GameStatus.X_WINS : GameStatus.O_WINS;
    }
}
