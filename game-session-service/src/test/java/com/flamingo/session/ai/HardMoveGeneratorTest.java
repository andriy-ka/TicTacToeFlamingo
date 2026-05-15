package com.flamingo.session.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;

import org.junit.jupiter.api.Test;

class HardMoveGeneratorTest {

    private static final int BOARD_SIZE = 3;
    private static final int MAX_MOVES = BOARD_SIZE * BOARD_SIZE;
    private static final int SELF_PLAY_GAME_COUNT = 3;
    private static final char EMPTY_CELL = ' ';
    private static final char PLAYER_X = 'X';
    private static final char PLAYER_O = 'O';
    private static final String IN_PROGRESS = "IN_PROGRESS";
    private static final String X_WINS = "X_WINS";
    private static final String O_WINS = "O_WINS";
    private static final String DRAW = "DRAW";

    private final HardMoveGenerator generator = new HardMoveGenerator();

    @Test
    void takes_obvious_winning_move() {
        char[][] board = {{'X','X',' '},{'O',' ',' '},{' ',' ','O'}};
        assertThat(generator.generate(board, PLAYER_X)).isEqualTo(new int[]{0, 2});
    }

    @Test
    void blocks_obvious_loss() {
        char[][] board = {{' ','O','O'},{' ','X',' '},{' ',' ','X'}};
        assertThat(generator.generate(board, PLAYER_X)).isEqualTo(new int[]{0, 0});
    }

    @Test
    void both_players_hard_always_draw() {
        for (int gameIndex = 0; gameIndex < SELF_PLAY_GAME_COUNT; gameIndex++) {
            char[][] board = new char[BOARD_SIZE][BOARD_SIZE];
            for (char[] row : board) Arrays.fill(row, EMPTY_CELL);

            char current = PLAYER_X;
            String outcome = IN_PROGRESS;
            int moves = 0;

            while (IN_PROGRESS.equals(outcome) && moves < MAX_MOVES) {
                int[] move = generator.generate(board, current);
                board[move[0]][move[1]] = current;
                moves++;
                outcome = evaluateBoard(board);
                current = current == PLAYER_X ? PLAYER_O : PLAYER_X;
            }

            assertThat(outcome)
                .as("HARD vs HARD game %d should always be a DRAW", gameIndex)
                .isEqualTo(DRAW);
        }
    }

    private String evaluateBoard(char[][] b) {
        for (int line = 0; line < BOARD_SIZE; line++) {
            if (b[line][0] != EMPTY_CELL && b[line][0] == b[line][1] && b[line][1] == b[line][2])
                return b[line][0] == PLAYER_X ? X_WINS : O_WINS;
            if (b[0][line] != EMPTY_CELL && b[0][line] == b[1][line] && b[1][line] == b[2][line])
                return b[0][line] == PLAYER_X ? X_WINS : O_WINS;
        }
        if (b[0][0] != EMPTY_CELL && b[0][0] == b[1][1] && b[1][1] == b[2][2])
            return b[0][0] == PLAYER_X ? X_WINS : O_WINS;
        if (b[0][2] != EMPTY_CELL && b[0][2] == b[1][1] && b[1][1] == b[2][0])
            return b[0][2] == PLAYER_X ? X_WINS : O_WINS;
        for (char[] row : b) for (char cell : row) if (cell == EMPTY_CELL) return IN_PROGRESS;
        return DRAW;
    }
}
