package com.flamingo.engine.service;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class BoardConverterTest {

    private final BoardConverter converter = new BoardConverter();

    @Test
    void toFlattened_emptyBoard() {
        char[][] board = {{' ',' ',' '},{' ',' ',' '},{' ',' ',' '}};
        assertThat(converter.toFlattened(board)).isEqualTo("         ");
    }

    @Test
    void toFlattened_mixedBoard() {
        char[][] board = {{'X','O',' '},{'X',' ','O'},{' ',' ','X'}};
        assertThat(converter.toFlattened(board)).isEqualTo("XO X O  X");
    }

    @Test
    void toCharBoard_roundTrip() {
        String flat = "XO X O  X";
        char[][] board = converter.toCharBoard(flat);
        assertThat(board[0][0]).isEqualTo('X');
        assertThat(board[0][1]).isEqualTo('O');
        assertThat(board[0][2]).isEqualTo(' ');
        assertThat(board[1][0]).isEqualTo('X');
        assertThat(board[2][2]).isEqualTo('X');
        assertThat(converter.toFlattened(board)).isEqualTo(flat);
    }

    @Test
    void toStringBoard_convertsToSingleCharStrings() {
        char[][] board = {{'X',' ','O'},{'O','X',' '},{' ','O','X'}};
        String[][] result = converter.toStringBoard(board);
        assertThat(result[0][0]).isEqualTo("X");
        assertThat(result[0][1]).isEqualTo(" ");
        assertThat(result[0][2]).isEqualTo("O");
        assertThat(result[2][2]).isEqualTo("X");
    }
}
