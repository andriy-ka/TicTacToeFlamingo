package com.flamingo.session.ai;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@Component
public class EasyMoveGenerator implements MoveGenerator {

    private final Random random = new Random();

    @Override
    public int[] generate(char[][] board, char player) {
        List<int[]> empty = emptyCells(board);
        return empty.get(random.nextInt(empty.size()));
    }

    static List<int[]> emptyCells(char[][] board) {
        List<int[]> cells = new ArrayList<>();
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 3; c++)
                if (board[r][c] == ' ') cells.add(new int[]{r, c});
        return cells;
    }
}
