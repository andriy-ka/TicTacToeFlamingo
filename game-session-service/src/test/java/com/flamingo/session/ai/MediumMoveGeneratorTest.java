package com.flamingo.session.ai;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class MediumMoveGeneratorTest {

    private final MediumMoveGenerator generator = new MediumMoveGenerator();

    @Test
    void takes_winning_move_immediately() {
        char[][] board = {{'X','X',' '},{'O',' ',' '},{' ',' ','O'}};
        assertThat(generator.generate(board, 'X')).isEqualTo(new int[]{0, 2});
    }

    @Test
    void blocks_opponent_win() {
        char[][] board = {{'X',' ',' '},{'O','O',' '},{' ',' ','X'}};
        assertThat(generator.generate(board, 'X')).isEqualTo(new int[]{1, 2});
    }

    @Test
    void prefers_own_win_over_blocking() {
        char[][] board = {{'X','X',' '},{'O',' ',' '},{'O','O',' '}};
        assertThat(generator.generate(board, 'X')).isEqualTo(new int[]{0, 2});
    }

    @Test
    void falls_back_to_any_empty_cell_when_no_threat() {
        char[][] board = {{'X',' ',' '},{' ','O',' '},{' ',' ',' '}};
        int[] move = generator.generate(board, 'X');
        assertThat(board[move[0]][move[1]]).isEqualTo(' ');
    }
}
