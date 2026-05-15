package com.flamingo.session.ai;

import org.springframework.stereotype.Component;

@Component
public class HardMoveGenerator implements MoveGenerator {

    private static final int BOARD_SIZE = EasyMoveGenerator.BOARD_SIZE;
    private static final char EMPTY_CELL = EasyMoveGenerator.EMPTY_CELL;
    private static final char PLAYER_X = 'X';
    private static final char PLAYER_O = 'O';
    private static final int X_WIN_SCORE = 10;
    private static final int O_WIN_SCORE = -10;
    private static final int DRAW_SCORE = 0;

    @Override
    public int[] generate(char[][] board, char player) {
        boolean maximizing = player == PLAYER_X;
        int bestScore = maximizing ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        int[] bestMove = null;

        for (int[] cell : EasyMoveGenerator.emptyCells(board)) {
            board[cell[0]][cell[1]] = player;
            int score = minimax(board, !maximizing);
            board[cell[0]][cell[1]] = EMPTY_CELL;

            if (maximizing ? score > bestScore : score < bestScore) {
                bestScore = score;
                bestMove = cell;
            }
        }
        return bestMove;
    }

    private int minimax(char[][] board, boolean maximizing) {
        int score = score(board);
        if (score != DRAW_SCORE || EasyMoveGenerator.emptyCells(board).isEmpty()) return score;

        char player = maximizing ? PLAYER_X : PLAYER_O;
        int best = maximizing ? Integer.MIN_VALUE : Integer.MAX_VALUE;

        for (int[] cell : EasyMoveGenerator.emptyCells(board)) {
            board[cell[0]][cell[1]] = player;
            int branchScore = minimax(board, !maximizing);
            board[cell[0]][cell[1]] = EMPTY_CELL;
            best = maximizing ? Math.max(best, branchScore) : Math.min(best, branchScore);
        }
        return best;
    }

    private int score(char[][] board) {
        for (int line = 0; line < BOARD_SIZE; line++) {
            if (board[line][0] != EMPTY_CELL && board[line][0] == board[line][1] && board[line][1] == board[line][2])
                return board[line][0] == PLAYER_X ? X_WIN_SCORE : O_WIN_SCORE;
            if (board[0][line] != EMPTY_CELL && board[0][line] == board[1][line] && board[1][line] == board[2][line])
                return board[0][line] == PLAYER_X ? X_WIN_SCORE : O_WIN_SCORE;
        }
        if (board[0][0] != EMPTY_CELL && board[0][0] == board[1][1] && board[1][1] == board[2][2])
            return board[0][0] == PLAYER_X ? X_WIN_SCORE : O_WIN_SCORE;
        if (board[0][2] != EMPTY_CELL && board[0][2] == board[1][1] && board[1][1] == board[2][0])
            return board[0][2] == PLAYER_X ? X_WIN_SCORE : O_WIN_SCORE;
        return DRAW_SCORE;
    }
}
