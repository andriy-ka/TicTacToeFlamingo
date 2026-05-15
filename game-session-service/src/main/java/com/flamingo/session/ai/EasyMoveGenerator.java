package com.flamingo.session.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.springframework.stereotype.Component;

@Component
public class EasyMoveGenerator implements MoveGenerator {

    static final int BOARD_SIZE = 3;
    static final char EMPTY_CELL = ' ';

    private final Random random = new Random();

    @Override
    public int[] generate(char[][] board, char player) {
        List<int[]> empty = emptyCells(board);
        return empty.get(random.nextInt(empty.size()));
    }

    static List<int[]> emptyCells(char[][] board) {
        List<int[]> cells = new ArrayList<>();
        for (int row = 0; row < BOARD_SIZE; row++)
            for (int col = 0; col < BOARD_SIZE; col++)
                if (board[row][col] == EMPTY_CELL) cells.add(new int[]{row, col});
        return cells;
    }
}
