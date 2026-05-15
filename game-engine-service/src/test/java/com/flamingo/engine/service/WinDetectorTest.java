package com.flamingo.engine.service;

import com.flamingo.engine.domain.GameStatus;
import org.junit.jupiter.api.Test;
import static com.flamingo.engine.domain.GameStatus.*;
import static org.assertj.core.api.Assertions.assertThat;

class WinDetectorTest {

    private final WinDetector detector = new WinDetector();

    @Test void row0_x_wins() {
        assertThat(detect(new char[][]{{'X','X','X'},{' ',' ',' '},{' ',' ',' '}})).isEqualTo(X_WINS);
    }
    @Test void row1_o_wins() {
        assertThat(detect(new char[][]{{' ',' ',' '},{'O','O','O'},{' ',' ',' '}})).isEqualTo(O_WINS);
    }
    @Test void row2_x_wins() {
        assertThat(detect(new char[][]{{' ',' ',' '},{' ',' ',' '},{'X','X','X'}})).isEqualTo(X_WINS);
    }
    @Test void col0_x_wins() {
        assertThat(detect(new char[][]{{'X',' ',' '},{'X',' ',' '},{'X',' ',' '}})).isEqualTo(X_WINS);
    }
    @Test void col1_o_wins() {
        assertThat(detect(new char[][]{{' ','O',' '},{' ','O',' '},{' ','O',' '}})).isEqualTo(O_WINS);
    }
    @Test void col2_x_wins() {
        assertThat(detect(new char[][]{{' ',' ','X'},{' ',' ','X'},{' ',' ','X'}})).isEqualTo(X_WINS);
    }
    @Test void main_diagonal_x_wins() {
        assertThat(detect(new char[][]{{'X',' ',' '},{' ','X',' '},{' ',' ','X'}})).isEqualTo(X_WINS);
    }
    @Test void anti_diagonal_o_wins() {
        assertThat(detect(new char[][]{{' ',' ','O'},{' ','O',' '},{'O',' ',' '}})).isEqualTo(O_WINS);
    }
    @Test void draw() {
        assertThat(detect(new char[][]{{'X','O','X'},{'X','X','O'},{'O','X','O'}})).isEqualTo(DRAW);
    }
    @Test void in_progress_empty_cells() {
        assertThat(detect(new char[][]{{'X','O',' '},{' ',' ',' '},{' ',' ',' '}})).isEqualTo(IN_PROGRESS);
    }

    private GameStatus detect(char[][] board) {
        return detector.detect(board);
    }
}
