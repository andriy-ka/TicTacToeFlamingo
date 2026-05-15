package com.flamingo.engine.service;

import com.flamingo.engine.domain.GameStatus;
import com.flamingo.engine.exception.GameAlreadyOverException;
import com.flamingo.engine.exception.InvalidMoveException;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoveValidatorTest {

    private final MoveValidator validator = new MoveValidator();

    private final char[][] emptyBoard = {
        {' ',' ',' '},{' ',' ',' '},{' ',' ',' '}
    };

    @Test
    void valid_move_no_exception() {
        assertThatNoException().isThrownBy(
            () -> validator.validate(emptyBoard, GameStatus.IN_PROGRESS, 'X', 1, 1));
    }

    @Test
    void game_already_over_throws() {
        assertThatThrownBy(
            () -> validator.validate(emptyBoard, GameStatus.X_WINS, 'X', 0, 0))
            .isInstanceOf(GameAlreadyOverException.class);
    }

    @Test
    void row_out_of_bounds_throws() {
        assertThatThrownBy(
            () -> validator.validate(emptyBoard, GameStatus.IN_PROGRESS, 'X', 3, 0))
            .isInstanceOf(InvalidMoveException.class)
            .hasMessageContaining("out of bounds");
    }

    @Test
    void col_out_of_bounds_throws() {
        assertThatThrownBy(
            () -> validator.validate(emptyBoard, GameStatus.IN_PROGRESS, 'X', 0, -1))
            .isInstanceOf(InvalidMoveException.class)
            .hasMessageContaining("out of bounds");
    }

    @Test
    void occupied_cell_throws() {
        char[][] board = {{'X',' ',' '},{' ',' ',' '},{' ',' ',' '}};
        assertThatThrownBy(
            () -> validator.validate(board, GameStatus.IN_PROGRESS, 'O', 0, 0))
            .isInstanceOf(InvalidMoveException.class)
            .hasMessageContaining("occupied");
    }
}
