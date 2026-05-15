package com.flamingo.session.ai;

import org.junit.jupiter.api.Test;
import java.util.Arrays;
import static org.assertj.core.api.Assertions.assertThat;

class HardMoveGeneratorTest {

    private final HardMoveGenerator generator = new HardMoveGenerator();

    @Test
    void takes_obvious_winning_move() {
        char[][] board = {{'X','X',' '},{'O',' ',' '},{' ',' ','O'}};
        assertThat(generator.generate(board, 'X')).isEqualTo(new int[]{0, 2});
    }

    @Test
    void blocks_obvious_loss() {
        char[][] board = {{' ','O','O'},{' ','X',' '},{' ',' ','X'}};
        assertThat(generator.generate(board, 'X')).isEqualTo(new int[]{0, 0});
    }

    @Test
    void both_players_hard_always_draw() {
        for (int game = 0; game < 3; game++) {
            char[][] board = new char[3][3];
            for (char[] row : board) Arrays.fill(row, ' ');

            char current = 'X';
            String outcome = "IN_PROGRESS";
            int moves = 0;

            while ("IN_PROGRESS".equals(outcome) && moves < 9) {
                int[] move = generator.generate(board, current);
                board[move[0]][move[1]] = current;
                moves++;
                outcome = evaluateBoard(board);
                current = current == 'X' ? 'O' : 'X';
            }

            assertThat(outcome)
                .as("HARD vs HARD game %d should always be a DRAW", game)
                .isEqualTo("DRAW");
        }
    }

    private String evaluateBoard(char[][] b) {
        for (int i = 0; i < 3; i++) {
            if (b[i][0] != ' ' && b[i][0] == b[i][1] && b[i][1] == b[i][2])
                return b[i][0] == 'X' ? "X_WINS" : "O_WINS";
            if (b[0][i] != ' ' && b[0][i] == b[1][i] && b[1][i] == b[2][i])
                return b[0][i] == 'X' ? "X_WINS" : "O_WINS";
        }
        if (b[0][0] != ' ' && b[0][0] == b[1][1] && b[1][1] == b[2][2])
            return b[0][0] == 'X' ? "X_WINS" : "O_WINS";
        if (b[0][2] != ' ' && b[0][2] == b[1][1] && b[1][1] == b[2][0])
            return b[0][2] == 'X' ? "X_WINS" : "O_WINS";
        for (char[] row : b) for (char c : row) if (c == ' ') return "IN_PROGRESS";
        return "DRAW";
    }
}
