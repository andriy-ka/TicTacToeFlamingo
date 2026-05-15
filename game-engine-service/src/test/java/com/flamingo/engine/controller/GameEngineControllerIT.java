package com.flamingo.engine.controller;

import com.flamingo.engine.domain.GameStatus;
import com.flamingo.engine.dto.GameStateResponse;
import com.flamingo.engine.dto.MakeMoveRequest;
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

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class GameEngineControllerIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres =
        new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void createGame_returns201_with_empty_board() {
        ResponseEntity<GameStateResponse> response =
            restTemplate.postForEntity("/games", null, GameStateResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().gameId()).isNotBlank();
        assertThat(response.getBody().status()).isEqualTo(GameStatus.IN_PROGRESS);
        assertThat(response.getBody().currentPlayer()).isEqualTo('X');
        assertThat(response.getBody().winner()).isNull();
        assertThat(response.getBody().board()).hasDimensions(3, 3);
    }

    @Test
    void makeMove_updatesBoard_and_switches_player() {
        String gameId = createGame();

        ResponseEntity<GameStateResponse> response = restTemplate.postForEntity(
            "/games/" + gameId + "/move",
            new MakeMoveRequest('X', 0, 0),
            GameStateResponse.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody().board()[0][0]).isEqualTo("X");
        assertThat(response.getBody().currentPlayer()).isEqualTo('O');
        assertThat(response.getBody().status()).isEqualTo(GameStatus.IN_PROGRESS);
    }

    @Test
    void makeMove_occupiedCell_returns400() {
        String gameId = createGame();
        restTemplate.postForEntity("/games/" + gameId + "/move",
            new MakeMoveRequest('X', 0, 0), GameStateResponse.class);

        ResponseEntity<String> response = restTemplate.postForEntity(
            "/games/" + gameId + "/move",
            new MakeMoveRequest('O', 0, 0), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void getGame_notFound_returns404() {
        ResponseEntity<String> response =
            restTemplate.getForEntity("/games/no-such-id", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void completeGame_xWins_statusUpdated() {
        String gameId = createGame();
        // X wins top row: X(0,0) O(1,0) X(0,1) O(1,1) X(0,2)
        move(gameId, 'X', 0, 0);
        move(gameId, 'O', 1, 0);
        move(gameId, 'X', 0, 1);
        move(gameId, 'O', 1, 1);

        ResponseEntity<GameStateResponse> last = restTemplate.postForEntity(
            "/games/" + gameId + "/move",
            new MakeMoveRequest('X', 0, 2),
            GameStateResponse.class);

        assertThat(last.getBody().status()).isEqualTo(GameStatus.X_WINS);
        assertThat(last.getBody().winner()).isEqualTo('X');
        assertThat(last.getBody().currentPlayer()).isNull();
    }

    @Test
    void moveOnFinishedGame_returns409() {
        String gameId = createGame();
        move(gameId, 'X', 0, 0);
        move(gameId, 'O', 1, 0);
        move(gameId, 'X', 0, 1);
        move(gameId, 'O', 1, 1);
        move(gameId, 'X', 0, 2); // X wins

        ResponseEntity<String> response = restTemplate.postForEntity(
            "/games/" + gameId + "/move",
            new MakeMoveRequest('O', 2, 0), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    // helpers
    private String createGame() {
        return restTemplate.postForObject("/games", null, GameStateResponse.class).gameId();
    }

    private void move(String gameId, char player, int row, int col) {
        restTemplate.postForEntity("/games/" + gameId + "/move",
            new MakeMoveRequest(player, row, col), GameStateResponse.class);
    }
}
