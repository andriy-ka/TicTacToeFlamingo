package com.flamingo.engine.controller;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.flamingo.engine.domain.GameStatus;
import com.flamingo.engine.dto.GameStateResponse;
import com.flamingo.engine.dto.MakeMoveRequest;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class GameEngineControllerIT {

    private static final String POSTGRES_IMAGE = "postgres:16-alpine";
    private static final String GAMES_PATH = "/games";
    private static final String UNKNOWN_GAME_PATH = GAMES_PATH + "/no-such-id";
    private static final String MOVE_SUFFIX = "/move";
    private static final int BOARD_SIZE = 3;
    private static final char PLAYER_X = 'X';
    private static final char PLAYER_O = 'O';

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(POSTGRES_IMAGE);

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void createGame_returns201_with_empty_board() {
        ResponseEntity<GameStateResponse> response =
            restTemplate.postForEntity(GAMES_PATH, null, GameStateResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().gameId()).isNotBlank();
        assertThat(response.getBody().status()).isEqualTo(GameStatus.IN_PROGRESS);
        assertThat(response.getBody().currentPlayer()).isEqualTo(PLAYER_X);
        assertThat(response.getBody().winner()).isNull();
        assertThat(response.getBody().board()).hasDimensions(BOARD_SIZE, BOARD_SIZE);
    }

    @Test
    void makeMove_updatesBoard_and_switches_player() {
        String gameId = createGame();

        ResponseEntity<GameStateResponse> response = restTemplate.postForEntity(
            movePath(gameId),
            new MakeMoveRequest(PLAYER_X, 0, 0),
            GameStateResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().board()[0][0]).isEqualTo(String.valueOf(PLAYER_X));
        assertThat(response.getBody().currentPlayer()).isEqualTo(PLAYER_O);
        assertThat(response.getBody().status()).isEqualTo(GameStatus.IN_PROGRESS);
    }

    @Test
    void makeMove_occupiedCell_returns400() {
        String gameId = createGame();
        restTemplate.postForEntity(movePath(gameId),
            new MakeMoveRequest(PLAYER_X, 0, 0), GameStateResponse.class);

        ResponseEntity<String> response = restTemplate.postForEntity(
            movePath(gameId),
            new MakeMoveRequest(PLAYER_O, 0, 0), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void getGame_notFound_returns404() {
        ResponseEntity<String> response =
            restTemplate.getForEntity(UNKNOWN_GAME_PATH, String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void completeGame_xWins_statusUpdated() {
        String gameId = createGame();
        // X wins top row: X(0,0) O(1,0) X(0,1) O(1,1) X(0,2)
        move(gameId, PLAYER_X, 0, 0);
        move(gameId, PLAYER_O, 1, 0);
        move(gameId, PLAYER_X, 0, 1);
        move(gameId, PLAYER_O, 1, 1);

        ResponseEntity<GameStateResponse> last = restTemplate.postForEntity(
            movePath(gameId),
            new MakeMoveRequest(PLAYER_X, 0, 2),
            GameStateResponse.class);

        assertThat(last.getBody().status()).isEqualTo(GameStatus.X_WINS);
        assertThat(last.getBody().winner()).isEqualTo(PLAYER_X);
        assertThat(last.getBody().currentPlayer()).isNull();
    }

    @Test
    void moveOnFinishedGame_returns409() {
        String gameId = createGame();
        move(gameId, PLAYER_X, 0, 0);
        move(gameId, PLAYER_O, 1, 0);
        move(gameId, PLAYER_X, 0, 1);
        move(gameId, PLAYER_O, 1, 1);
        move(gameId, PLAYER_X, 0, 2); // X wins

        ResponseEntity<String> response = restTemplate.postForEntity(
            movePath(gameId),
            new MakeMoveRequest(PLAYER_O, 2, 0), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    // helpers
    private String createGame() {
        return restTemplate.postForObject(GAMES_PATH, null, GameStateResponse.class).gameId();
    }

    private void move(String gameId, char player, int row, int col) {
        restTemplate.postForEntity(movePath(gameId),
            new MakeMoveRequest(player, row, col), GameStateResponse.class);
    }

    private static String movePath(String gameId) {
        return GAMES_PATH + "/" + gameId + MOVE_SUFFIX;
    }
}
