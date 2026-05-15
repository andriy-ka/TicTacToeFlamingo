package com.flamingo.session.ai;

import java.util.List;
import java.util.Random;

import org.springframework.stereotype.Component;

@Component
public class MediumMoveGenerator implements MoveGenerator {

    private static final int BOARD_SIZE = EasyMoveGenerator.BOARD_SIZE;
    private static final char EMPTY_CELL = EasyMoveGenerator.EMPTY_CELL;
    private static final char PLAYER_X = 'X';
    private static final char PLAYER_O = 'O';

    private final Random random = new Random();

    @Override
    public int[] generate(char[][] board, char player) {
        int[] win = findWinningMove(board, player);
        if (win != null) return win;

        char opponent = player == PLAYER_X ? PLAYER_O : PLAYER_X;
        int[] block = findWinningMove(board, opponent);
        if (block != null) return block;

        List<int[]> empty = EasyMoveGenerator.emptyCells(board);
        return empty.get(random.nextInt(empty.size()));
    }

    private int[] findWinningMove(char[][] board, char p) {
        for (int[] cell : EasyMoveGenerator.emptyCells(board)) {
            board[cell[0]][cell[1]] = p;
            boolean wins = checkWin(board, p);
            board[cell[0]][cell[1]] = EMPTY_CELL;
            if (wins) return cell;
        }
        return null;
    }

    private boolean checkWin(char[][] board, char p) {
        for (int line = 0; line < BOARD_SIZE; line++) {
            if (board[line][0] == p && board[line][1] == p && board[line][2] == p) return true;
            if (board[0][line] == p && board[1][line] == p && board[2][line] == p) return true;
        }
        return (board[0][0] == p && board[1][1] == p && board[2][2] == p)
            || (board[0][2] == p && board[1][1] == p && board[2][0] == p);
    }
}
