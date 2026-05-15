# Part 2: game-engine-service — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Implement the full game-engine-service: board management, move validation, win detection, REST API, and integration tests against a real PostgreSQL container.

**Architecture:** Pure game logic service. No AI, no SSE. `BoardConverter` handles `char[][]` ↔ `VARCHAR(9)` ↔ `String[][]` conversions. `WinDetector` and `MoveValidator` are stateless components. `GameService` orchestrates. `GameController` exposes three REST endpoints. All boards exposed as `String[][]` in JSON to avoid Jackson `char` serialization issues.

**Tech Stack:** Spring Boot 3.2.5, Spring Data JPA, Flyway 9, PostgreSQL (Testcontainers for tests), JUnit 5, AssertJ, Lombok

**Prerequisite:** Part 1 complete — Postgres running via `docker compose up postgres -d`

---

## File Map

```
game-engine-service/src/main/java/com/flamingo/engine/
├── GameEngineApplication.java          ← already created in Part 1
├── domain/
│   ├── GameStatus.java                 ← enum
│   └── Game.java                       ← JPA entity
├── repository/
│   └── GameRepository.java
├── service/
│   ├── BoardConverter.java
│   ├── WinDetector.java
│   ├── MoveValidator.java
│   └── GameService.java
├── dto/
│   ├── GameStateResponse.java
│   ├── MakeMoveRequest.java
│   └── ErrorResponse.java
├── exception/
│   ├── GameNotFoundException.java
│   ├── InvalidMoveException.java
│   ├── GameAlreadyOverException.java
│   └── GlobalExceptionHandler.java
└── controller/
    └── GameController.java

game-engine-service/src/test/java/com/flamingo/engine/
├── service/
│   ├── BoardConverterTest.java
│   ├── WinDetectorTest.java
│   └── MoveValidatorTest.java
└── controller/
    └── GameEngineControllerIT.java
```

---

## Task 1: Domain — GameStatus enum + Game entity

**Files:**
- Create: `game-engine-service/src/main/java/com/flamingo/engine/domain/GameStatus.java`
- Create: `game-engine-service/src/main/java/com/flamingo/engine/domain/Game.java`
- Create: `game-engine-service/src/main/java/com/flamingo/engine/repository/GameRepository.java`

- [ ] **Step 1: Create `GameStatus.java`**

```java
package com.flamingo.engine.domain;

public enum GameStatus {
    IN_PROGRESS, X_WINS, O_WINS, DRAW
}
```

- [ ] **Step 2: Create `Game.java`**

```java
package com.flamingo.engine.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

@Entity
@Table(name = "games")
@Getter @Setter @NoArgsConstructor
public class Game {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "board_state", length = 9, nullable = false)
    private String boardState;

    @Column(name = "current_player", length = 1)
    private Character currentPlayer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private GameStatus status;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static Game newGame(String id) {
        Game g = new Game();
        g.id = id;
        g.boardState = "         ";   // 9 spaces — empty board
        g.currentPlayer = 'X';
        g.status = GameStatus.IN_PROGRESS;
        return g;
    }
}
```

- [ ] **Step 3: Create `GameRepository.java`**

```java
package com.flamingo.engine.repository;

import com.flamingo.engine.domain.Game;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GameRepository extends JpaRepository<Game, String> {
}
```

- [ ] **Step 4: Verify compilation**

```bash
mvn compile -pl game-engine-service
```

Expected: `BUILD SUCCESS`

---

## Task 2: BoardConverter (TDD)

**Files:**
- Create: `game-engine-service/src/main/java/com/flamingo/engine/service/BoardConverter.java`
- Create: `game-engine-service/src/test/java/com/flamingo/engine/service/BoardConverterTest.java`

- [ ] **Step 1: Write failing test**

```java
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
```

- [ ] **Step 2: Run to confirm it fails**

```bash
mvn test -pl game-engine-service -Dtest=BoardConverterTest
```

Expected: `BUILD FAILURE` — `BoardConverter` does not exist yet.

- [ ] **Step 3: Implement `BoardConverter.java`**

```java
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
```

- [ ] **Step 4: Run tests — confirm pass**

```bash
mvn test -pl game-engine-service -Dtest=BoardConverterTest
```

Expected: `Tests run: 4, Failures: 0, Errors: 0`

- [ ] **Step 5: Commit**

```bash
git add game-engine-service/src
git commit -m "feat(engine): add BoardConverter with char[][] <-> String conversion"
```

---

## Task 3: WinDetector (TDD)

**Files:**
- Create: `game-engine-service/src/main/java/com/flamingo/engine/service/WinDetector.java`
- Create: `game-engine-service/src/test/java/com/flamingo/engine/service/WinDetectorTest.java`

- [ ] **Step 1: Write failing test**

```java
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
```

- [ ] **Step 2: Run to confirm it fails**

```bash
mvn test -pl game-engine-service -Dtest=WinDetectorTest
```

Expected: `BUILD FAILURE`

- [ ] **Step 3: Implement `WinDetector.java`**

```java
package com.flamingo.engine.service;

import com.flamingo.engine.domain.GameStatus;
import org.springframework.stereotype.Component;

@Component
public class WinDetector {

    public GameStatus detect(char[][] board) {
        for (int i = 0; i < 3; i++) {
            if (line(board[i][0], board[i][1], board[i][2])) return winner(board[i][0]);
            if (line(board[0][i], board[1][i], board[2][i])) return winner(board[0][i]);
        }
        if (line(board[0][0], board[1][1], board[2][2])) return winner(board[0][0]);
        if (line(board[0][2], board[1][1], board[2][0])) return winner(board[0][2]);

        for (char[] row : board) {
            for (char c : row) {
                if (c == ' ') return GameStatus.IN_PROGRESS;
            }
        }
        return GameStatus.DRAW;
    }

    private boolean line(char a, char b, char c) {
        return a != ' ' && a == b && b == c;
    }

    private GameStatus winner(char player) {
        return player == 'X' ? GameStatus.X_WINS : GameStatus.O_WINS;
    }
}
```

- [ ] **Step 4: Run tests — confirm pass**

```bash
mvn test -pl game-engine-service -Dtest=WinDetectorTest
```

Expected: `Tests run: 10, Failures: 0, Errors: 0`

- [ ] **Step 5: Commit**

```bash
git add game-engine-service/src
git commit -m "feat(engine): add WinDetector covering all rows, cols, diagonals, draw"
```

---

## Task 4: Exceptions + MoveValidator (TDD)

**Files:**
- Create: `game-engine-service/src/main/java/com/flamingo/engine/exception/GameNotFoundException.java`
- Create: `game-engine-service/src/main/java/com/flamingo/engine/exception/InvalidMoveException.java`
- Create: `game-engine-service/src/main/java/com/flamingo/engine/exception/GameAlreadyOverException.java`
- Create: `game-engine-service/src/main/java/com/flamingo/engine/service/MoveValidator.java`
- Create: `game-engine-service/src/test/java/com/flamingo/engine/service/MoveValidatorTest.java`

- [ ] **Step 1: Create the three exception classes**

```java
// GameNotFoundException.java
package com.flamingo.engine.exception;
public class GameNotFoundException extends RuntimeException {
    public GameNotFoundException(String gameId) {
        super("Game not found: " + gameId);
    }
}
```

```java
// InvalidMoveException.java
package com.flamingo.engine.exception;
public class InvalidMoveException extends RuntimeException {
    public InvalidMoveException(String message) {
        super(message);
    }
}
```

```java
// GameAlreadyOverException.java
package com.flamingo.engine.exception;
public class GameAlreadyOverException extends RuntimeException {
    public GameAlreadyOverException(String gameId) {
        super("Game " + gameId + " is already over");
    }
}
```

- [ ] **Step 2: Write failing test**

```java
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
```

- [ ] **Step 3: Run to confirm it fails**

```bash
mvn test -pl game-engine-service -Dtest=MoveValidatorTest
```

Expected: `BUILD FAILURE`

- [ ] **Step 4: Implement `MoveValidator.java`**

```java
package com.flamingo.engine.service;

import com.flamingo.engine.domain.GameStatus;
import com.flamingo.engine.exception.GameAlreadyOverException;
import com.flamingo.engine.exception.InvalidMoveException;
import org.springframework.stereotype.Component;

@Component
public class MoveValidator {

    public void validate(char[][] board, GameStatus status, char player, int row, int col) {
        if (status != GameStatus.IN_PROGRESS) {
            throw new GameAlreadyOverException("game");
        }
        if (row < 0 || row > 2 || col < 0 || col > 2) {
            throw new InvalidMoveException(
                "Position (" + row + "," + col + ") is out of bounds");
        }
        if (board[row][col] != ' ') {
            throw new InvalidMoveException(
                "Cell (" + row + "," + col + ") is already occupied");
        }
    }
}
```

- [ ] **Step 5: Run tests — confirm pass**

```bash
mvn test -pl game-engine-service -Dtest=MoveValidatorTest
```

Expected: `Tests run: 5, Failures: 0, Errors: 0`

- [ ] **Step 6: Commit**

```bash
git add game-engine-service/src
git commit -m "feat(engine): add MoveValidator and exception types"
```

---

## Task 5: DTOs + GlobalExceptionHandler

**Files:**
- Create: `game-engine-service/src/main/java/com/flamingo/engine/dto/MakeMoveRequest.java`
- Create: `game-engine-service/src/main/java/com/flamingo/engine/dto/GameStateResponse.java`
- Create: `game-engine-service/src/main/java/com/flamingo/engine/dto/ErrorResponse.java`
- Create: `game-engine-service/src/main/java/com/flamingo/engine/exception/GlobalExceptionHandler.java`

- [ ] **Step 1: Create DTOs**

```java
// MakeMoveRequest.java
package com.flamingo.engine.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record MakeMoveRequest(
    @NotNull Character player,
    @Min(0) @Max(2) int row,
    @Min(0) @Max(2) int col
) {}
```

```java
// GameStateResponse.java
package com.flamingo.engine.dto;

import com.flamingo.engine.domain.GameStatus;

public record GameStateResponse(
    String gameId,
    String[][] board,   // String[][] avoids Jackson char serialization issues
    GameStatus status,
    Character currentPlayer,
    Character winner
) {}
```

```java
// ErrorResponse.java
package com.flamingo.engine.dto;

import java.time.Instant;

public record ErrorResponse(Instant timestamp, int status, String message) {}
```

- [ ] **Step 2: Create `GlobalExceptionHandler.java`**

```java
package com.flamingo.engine.exception;

import com.flamingo.engine.dto.ErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(GameNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(GameNotFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(new ErrorResponse(Instant.now(), 404, e.getMessage()));
    }

    @ExceptionHandler(InvalidMoveException.class)
    public ResponseEntity<ErrorResponse> handleInvalidMove(InvalidMoveException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
            .body(new ErrorResponse(Instant.now(), 400, e.getMessage()));
    }

    @ExceptionHandler(GameAlreadyOverException.class)
    public ResponseEntity<ErrorResponse> handleGameOver(GameAlreadyOverException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(new ErrorResponse(Instant.now(), 409, e.getMessage()));
    }
}
```

- [ ] **Step 3: Verify compilation**

```bash
mvn compile -pl game-engine-service
```

Expected: `BUILD SUCCESS`

---

## Task 6: GameService + GameController

**Files:**
- Create: `game-engine-service/src/main/java/com/flamingo/engine/service/GameService.java`
- Create: `game-engine-service/src/main/java/com/flamingo/engine/controller/GameController.java`

- [ ] **Step 1: Create `GameService.java`**

```java
package com.flamingo.engine.service;

import com.flamingo.engine.domain.Game;
import com.flamingo.engine.domain.GameStatus;
import com.flamingo.engine.exception.GameNotFoundException;
import com.flamingo.engine.repository.GameRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class GameService {

    private final GameRepository gameRepository;
    private final BoardConverter boardConverter;
    private final MoveValidator moveValidator;
    private final WinDetector winDetector;

    public Game createGame() {
        Game game = Game.newGame(UUID.randomUUID().toString());
        return gameRepository.save(game);
    }

    @Transactional
    public Game makeMove(String gameId, char player, int row, int col) {
        Game game = gameRepository.findById(gameId)
            .orElseThrow(() -> new GameNotFoundException(gameId));

        char[][] board = boardConverter.toCharBoard(game.getBoardState());
        moveValidator.validate(board, game.getStatus(), player, row, col);

        board[row][col] = player;
        GameStatus newStatus = winDetector.detect(board);

        game.setBoardState(boardConverter.toFlattened(board));
        game.setStatus(newStatus);
        game.setCurrentPlayer(newStatus == GameStatus.IN_PROGRESS
            ? (player == 'X' ? 'O' : 'X')
            : null);

        return gameRepository.save(game);
    }

    @Transactional(readOnly = true)
    public Game getGame(String gameId) {
        return gameRepository.findById(gameId)
            .orElseThrow(() -> new GameNotFoundException(gameId));
    }
}
```

- [ ] **Step 2: Create `GameController.java`**

```java
package com.flamingo.engine.controller;

import com.flamingo.engine.domain.Game;
import com.flamingo.engine.domain.GameStatus;
import com.flamingo.engine.dto.GameStateResponse;
import com.flamingo.engine.dto.MakeMoveRequest;
import com.flamingo.engine.service.BoardConverter;
import com.flamingo.engine.service.GameService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/games")
@RequiredArgsConstructor
public class GameController {

    private final GameService gameService;
    private final BoardConverter boardConverter;

    @PostMapping
    public ResponseEntity<GameStateResponse> createGame() {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(toResponse(gameService.createGame()));
    }

    @PostMapping("/{gameId}/move")
    public GameStateResponse makeMove(@PathVariable String gameId,
                                      @RequestBody @Valid MakeMoveRequest request) {
        return toResponse(gameService.makeMove(gameId, request.player(), request.row(), request.col()));
    }

    @GetMapping("/{gameId}")
    public GameStateResponse getGame(@PathVariable String gameId) {
        return toResponse(gameService.getGame(gameId));
    }

    private GameStateResponse toResponse(Game game) {
        char[][] charBoard = boardConverter.toCharBoard(game.getBoardState());
        String[][] board = boardConverter.toStringBoard(charBoard);
        Character winner = switch (game.getStatus()) {
            case X_WINS -> 'X';
            case O_WINS -> 'O';
            default -> null;
        };
        return new GameStateResponse(
            game.getId(), board, game.getStatus(), game.getCurrentPlayer(), winner);
    }
}
```

- [ ] **Step 3: Verify compilation**

```bash
mvn compile -pl game-engine-service
```

Expected: `BUILD SUCCESS`

- [ ] **Step 4: Smoke test — start engine manually**

```bash
mvn spring-boot:run -pl game-engine-service
```

In a second terminal:
```bash
curl -s -X POST http://localhost:8081/games | python -m json.tool
```

Expected response:
```json
{
  "gameId": "<some-uuid>",
  "board": [[" "," "," "],[" "," "," "],[" "," "," "]],
  "status": "IN_PROGRESS",
  "currentPlayer": "X",
  "winner": null
}
```

Stop the service with Ctrl+C.

- [ ] **Step 5: Commit**

```bash
git add game-engine-service/src
git commit -m "feat(engine): GameService and GameController — POST /games, POST /games/{id}/move, GET /games/{id}"
```

---

## Task 7: Integration Test (Testcontainers)

**Files:**
- Create: `game-engine-service/src/test/java/com/flamingo/engine/controller/GameEngineControllerIT.java`

- [ ] **Step 1: Write integration test**

```java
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
        assertThat(response.getBody().board()).hasSize(3);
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
```

- [ ] **Step 2: Run integration tests**

```bash
mvn test -pl game-engine-service -Dtest=GameEngineControllerIT
```

Expected: `Tests run: 6, Failures: 0, Errors: 0`  
(Testcontainers pulls `postgres:16-alpine` on first run — may take ~30s)

- [ ] **Step 3: Run all engine tests**

```bash
mvn test -pl game-engine-service
```

Expected: All tests pass (BoardConverter: 4, WinDetector: 10, MoveValidator: 5, IT: 6 = 25 total)

- [ ] **Step 4: Commit**

```bash
git add game-engine-service/src
git commit -m "test(engine): add GameEngineControllerIT with Testcontainers — 6 scenarios"
```
