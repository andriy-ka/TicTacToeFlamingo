package com.flamingo.session.ai;

import org.springframework.stereotype.Component;

@Component
public class HardMoveGenerator implements MoveGenerator {

    @Override
    public int[] generate(char[][] board, char player) {
        boolean maximizing = player == 'X';
        int bestScore = maximizing ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        int[] bestMove = null;

        for (int[] cell : EasyMoveGenerator.emptyCells(board)) {
            board[cell[0]][cell[1]] = player;
            int score = minimax(board, !maximizing);
            board[cell[0]][cell[1]] = ' ';

            if (maximizing ? score > bestScore : score < bestScore) {
                bestScore = score;
                bestMove = cell;
            }
        }
        return bestMove;
    }

    private int minimax(char[][] board, boolean maximizing) {
        int score = score(board);
        if (score != 0 || EasyMoveGenerator.emptyCells(board).isEmpty()) return score;

        char player = maximizing ? 'X' : 'O';
        int best = maximizing ? Integer.MIN_VALUE : Integer.MAX_VALUE;

        for (int[] cell : EasyMoveGenerator.emptyCells(board)) {
            board[cell[0]][cell[1]] = player;
            int s = minimax(board, !maximizing);
            board[cell[0]][cell[1]] = ' ';
            best = maximizing ? Math.max(best, s) : Math.min(best, s);
        }
        return best;
    }

    private int score(char[][] board) {
        for (int i = 0; i < 3; i++) {
            if (board[i][0] != ' ' && board[i][0] == board[i][1] && board[i][1] == board[i][2])
                return board[i][0] == 'X' ? 10 : -10;
            if (board[0][i] != ' ' && board[0][i] == board[1][i] && board[1][i] == board[2][i])
                return board[0][i] == 'X' ? 10 : -10;
        }
        if (board[0][0] != ' ' && board[0][0] == board[1][1] && board[1][1] == board[2][2])
            return board[0][0] == 'X' ? 10 : -10;
        if (board[0][2] != ' ' && board[0][2] == board[1][1] && board[1][1] == board[2][0])
            return board[0][2] == 'X' ? 10 : -10;
        return 0;
    }
}
