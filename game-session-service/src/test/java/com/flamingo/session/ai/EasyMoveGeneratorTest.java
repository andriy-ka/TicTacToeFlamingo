package com.flamingo.session.ai;

import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class EasyMoveGeneratorTest {

    private final EasyMoveGenerator generator = new EasyMoveGenerator();

    @RepeatedTest(20)
    void always_returns_an_empty_cell() {
        char[][] board = {{'X','O',' '},{' ','X',' '},{' ',' ','O'}};
        int[] move = generator.generate(board, 'X');
        assertThat(move).hasSize(2);
        assertThat(move[0]).isBetween(0, 2);
        assertThat(move[1]).isBetween(0, 2);
        assertThat(board[move[0]][move[1]]).isEqualTo(' ');
    }

    @RepeatedTest(10)
    void with_one_empty_cell_always_picks_it() {
        char[][] board = {{'X','O','X'},{'O','X','O'},{'O',' ','X'}};
        int[] move = generator.generate(board, 'O');
        assertThat(move).isEqualTo(new int[]{2, 1});
    }

    @Test
    void emptyCells_counts_all_free_cells() {
        char[][] board = {{'X',' ',' '},{' ',' ',' '},{' ',' ','O'}};
        assertThat(EasyMoveGenerator.emptyCells(board)).hasSize(7);
    }

    @Test
    void emptyCells_returns_empty_list_on_full_board() {
        char[][] board = {{'X','O','X'},{'O','X','O'},{'O','X','O'}};
        assertThat(EasyMoveGenerator.emptyCells(board)).isEmpty();
    }
}
