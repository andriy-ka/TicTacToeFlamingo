package com.flamingo.engine.service;

import org.springframework.stereotype.Component;

@Component
public class BoardConverter {

    private static final int BOARD_SIZE = 3;
    private static final int BOARD_CELL_COUNT = BOARD_SIZE * BOARD_SIZE;

    public String toFlattened(char[][] board) {
        StringBuilder sb = new StringBuilder(BOARD_CELL_COUNT);
        for (char[] row : board) {
            for (char cell : row) sb.append(cell);
        }
        return sb.toString();
    }

    public char[][] toCharBoard(String flat) {
        char[][] board = new char[BOARD_SIZE][BOARD_SIZE];
        for (int cellIndex = 0; cellIndex < BOARD_CELL_COUNT; cellIndex++) {
            board[cellIndex / BOARD_SIZE][cellIndex % BOARD_SIZE] = flat.charAt(cellIndex);
        }
        return board;
    }

    public String[][] toStringBoard(char[][] board) {
        String[][] result = new String[BOARD_SIZE][BOARD_SIZE];
        for (int row = 0; row < BOARD_SIZE; row++) {
            for (int col = 0; col < BOARD_SIZE; col++) {
                result[row][col] = String.valueOf(board[row][col]);
            }
        }
        return result;
    }
}
