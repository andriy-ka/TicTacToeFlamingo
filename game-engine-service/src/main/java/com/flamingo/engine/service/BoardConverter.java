package com.flamingo.engine.service;

import org.springframework.stereotype.Component;

@Component
public class BoardConverter {

    public String toFlattened(char[][] board) {
        StringBuilder sb = new StringBuilder(9);
        for (char[] row : board) {
            for (char c : row) sb.append(c);
        }
        return sb.toString();
    }

    public char[][] toCharBoard(String flat) {
        char[][] board = new char[3][3];
        for (int i = 0; i < 9; i++) {
            board[i / 3][i % 3] = flat.charAt(i);
        }
        return board;
    }

    public String[][] toStringBoard(char[][] board) {
        String[][] result = new String[3][3];
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                result[r][c] = String.valueOf(board[r][c]);
            }
        }
        return result;
    }
}
