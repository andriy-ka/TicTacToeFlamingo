package com.flamingo.session.ai;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Random;

@Component
public class MediumMoveGenerator implements MoveGenerator {

    private final Random random = new Random();

    @Override
    public int[] generate(char[][] board, char player) {
        int[] win = findWinningMove(board, player);
        if (win != null) return win;

        char opponent = player == 'X' ? 'O' : 'X';
        int[] block = findWinningMove(board, opponent);
        if (block != null) return block;

        List<int[]> empty = EasyMoveGenerator.emptyCells(board);
        return empty.get(random.nextInt(empty.size()));
    }

    private int[] findWinningMove(char[][] board, char p) {
        for (int[] cell : EasyMoveGenerator.emptyCells(board)) {
            board[cell[0]][cell[1]] = p;
            boolean wins = checkWin(board, p);
            board[cell[0]][cell[1]] = ' ';
            if (wins) return cell;
        }
        return null;
    }

    private boolean checkWin(char[][] board, char p) {
        for (int i = 0; i < 3; i++) {
            if (board[i][0] == p && board[i][1] == p && board[i][2] == p) return true;
            if (board[0][i] == p && board[1][i] == p && board[2][i] == p) return true;
        }
        return (board[0][0] == p && board[1][1] == p && board[2][2] == p)
            || (board[0][2] == p && board[1][1] == p && board[2][0] == p);
    }
}
