package com.flamingo.session.ai;

public interface MoveGenerator {
    // Returns int[]{row, col} of the chosen move
    int[] generate(char[][] board, char player);
}
