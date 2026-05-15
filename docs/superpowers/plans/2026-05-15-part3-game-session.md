# Part 3: game-session-service — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Implement the full game-session-service: AI move generators, async simulation loop, SSE broadcasting, REST API, and integration tests with WireMock + Testcontainers.

**Architecture:** `SimulationService` runs in a `@Async` background thread, calls the engine via `RestClient`, and broadcasts each move to the browser via `SseEmitterRegistry`. Three AI strategies (Easy/Medium/Hard) implement a common `MoveGenerator` interface. `SessionService` handles all DB operations so each step of the simulation commits independently.

**Tech Stack:** Spring Boot 3.2.5, Spring Data JPA, RestClient, SseEmitter, `@Async`, Flyway 9, Testcontainers, WireMock 3, WebTestClient (webflux test dep)

**Prerequisite:** Part 1 complete, `docker compose up postgres -d` running.

---

## File Map

```
game-session-service/src/main/java/com/flamingo/session/
├── GameSessionApplication.java           ← Part 1
├── config/
│   └── AsyncConfig.java
├── domain/
│   ├── GameStatus.java
│   ├── Difficulty.java
│   ├── SessionStatus.java
│   ├── GameSession.java
│   └── Move.java
├── repository/
│   ├── SessionRepository.java
│   └── MoveRepository.java
├── ai/
│   ├── MoveGenerator.java
│   ├── EasyMoveGenerator.java
│   ├── MediumMoveGenerator.java
│   ├── HardMoveGenerator.java
│   └── MoveGeneratorFactory.java
├── client/
│   └── GameEngineClient.java
├── service/
│   ├── SseEmitterRegistry.java
│   ├── SessionService.java
│   └── SimulationService.java
├── dto/
│   ├── CreateSessionRequest.java
│   ├── SessionResponse.java
│   ├── MoveRecord.java
│   ├── SessionDetailResponse.java
│   ├── SseMoveEvent.java
│   ├── SseGameOverEvent.java
│   ├── SseErrorEvent.java
│   ├── ErrorResponse.java
│   └── engine/
│       ├── EngineGameStateResponse.java
│       └── EngineMakeMoveRequest.java
├── exception/
│   ├── SessionNotFoundException.java
│   ├── SessionAlreadyRunningException.java
│   ├── GameEngineException.java
│   └── GlobalExceptionHandler.java
└── controller/
    └── SessionController.java

game-session-service/src/test/java/com/flamingo/session/
├── ai/
│   ├── EasyMoveGeneratorTest.java
│   ├── MediumMoveGeneratorTest.java
│   └── HardMoveGeneratorTest.java
└── controller/
    ├── SessionControllerIT.java
    └── SseStreamIT.java
```

---

## Task 1: Domain enums + JPA entities + repositories + AsyncConfig

**Files:**
- Create: `domain/GameStatus.java`, `domain/Difficulty.java`, `domain/SessionStatus.java`
- Create: `domain/GameSession.java`, `domain/Move.java`
- Create: `repository/SessionRepository.java`, `repository/MoveRepository.java`
- Create: `config/AsyncConfig.java`

- [ ] **Step 1: Create enums**

```java
// domain/GameStatus.java
package com.flamingo.session.domain;
public enum GameStatus { IN_PROGRESS, X_WINS, O_WINS, DRAW }
```

```java
// domain/Difficulty.java
package com.flamingo.session.domain;
public enum Difficulty { EASY, MEDIUM, HARD }
```

```java
// domain/SessionStatus.java
package com.flamingo.session.domain;
public enum SessionStatus { CREATED, RUNNING, FINISHED }
```

- [ ] **Step 2: Create `GameSession.java`**

```java
package com.flamingo.session.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sessions")
@Getter @Setter @NoArgsConstructor
public class GameSession {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "game_id", length = 36, nullable = false)
    private String gameId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Difficulty difficulty;

    @Column(name = "move_delay_ms", nullable = false)
    private int moveDelayMs;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SessionStatus status;

    @OneToMany(mappedBy = "session", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @OrderBy("moveNumber ASC")
    private List<Move> moves = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
```

- [ ] **Step 3: Create `Move.java`**

```java
package com.flamingo.session.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "moves")
@Getter @Setter @NoArgsConstructor
public class Move {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id", nullable = false)
    private GameSession session;

    @Column(name = "move_number", nullable = false)
    private int moveNumber;

    @Column(nullable = false, length = 1)
    private char player;

    @Column(name = "row_pos", nullable = false)
    private int row;

    @Column(name = "col_pos", nullable = false)
    private int col;

    @Column(name = "board_state", length = 9, nullable = false)
    private String boardState;

    @Enumerated(EnumType.STRING)
    @Column(name = "game_status", nullable = false)
    private GameStatus gameStatus;

    @Column(name = "played_at", nullable = false)
    private Instant playedAt;
}
```

- [ ] **Step 4: Create repositories**

```java
// repository/SessionRepository.java
package com.flamingo.session.repository;

import com.flamingo.session.domain.GameSession;
import jakarta.persistence.QueryHint;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface SessionRepository extends JpaRepository<GameSession, String> {

    @EntityGraph(attributePaths = "moves")
    @Query("SELECT s FROM GameSession s WHERE s.id = :id")
    Optional<GameSession> findByIdWithMoves(@Param("id") String id);
}
```

```java
// repository/MoveRepository.java
package com.flamingo.session.repository;

import com.flamingo.session.domain.Move;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MoveRepository extends JpaRepository<Move, Long> {
}
```

- [ ] **Step 5: Create `AsyncConfig.java`**

```java
package com.flamingo.session.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@Configuration
@EnableAsync
public class AsyncConfig {

    @Value("${simulation.executor.core-pool-size:5}")
    private int corePoolSize;

    @Value("${simulation.executor.max-pool-size:10}")
    private int maxPoolSize;

    @Bean("simulationExecutor")
    public Executor simulationExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(25);
        executor.setThreadNamePrefix("simulation-");
        executor.initialize();
        return executor;
    }
}
```

- [ ] **Step 6: Verify compilation**

```bash
mvn compile -pl game-session-service
```

Expected: `BUILD SUCCESS`

- [ ] **Step 7: Commit**

```bash
git add game-session-service/src
git commit -m "feat(session): domain entities, repositories, AsyncConfig"
```

---

## Task 2: EasyMoveGenerator (TDD)

**Files:**
- Create: `ai/MoveGenerator.java`
- Create: `ai/EasyMoveGenerator.java`
- Create: `test/.../ai/EasyMoveGeneratorTest.java`

- [ ] **Step 1: Create `MoveGenerator.java` interface**

```java
package com.flamingo.session.ai;

public interface MoveGenerator {
    // Returns int[]{row, col} of the chosen move
    int[] generate(char[][] board, char player);
}
```

- [ ] **Step 2: Write failing test**

```java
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
```

- [ ] **Step 3: Run to confirm failure**

```bash
mvn test -pl game-session-service -Dtest=EasyMoveGeneratorTest
```

Expected: `BUILD FAILURE`

- [ ] **Step 4: Implement `EasyMoveGenerator.java`**

```java
package com.flamingo.session.ai;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

@Component
public class EasyMoveGenerator implements MoveGenerator {

    private final Random random = new Random();

    @Override
    public int[] generate(char[][] board, char player) {
        List<int[]> empty = emptyCells(board);
        return empty.get(random.nextInt(empty.size()));
    }

    static List<int[]> emptyCells(char[][] board) {
        List<int[]> cells = new ArrayList<>();
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 3; c++)
                if (board[r][c] == ' ') cells.add(new int[]{r, c});
        return cells;
    }
}
```

- [ ] **Step 5: Run tests — confirm pass**

```bash
mvn test -pl game-session-service -Dtest=EasyMoveGeneratorTest
```

Expected: `Tests run: 32, Failures: 0` (20 repeated + 10 repeated + 2 single)

- [ ] **Step 6: Commit**

```bash
git add game-session-service/src
git commit -m "feat(session): EasyMoveGenerator — random empty cell selection"
```

---

## Task 3: MediumMoveGenerator (TDD)

**Files:**
- Create: `ai/MediumMoveGenerator.java`
- Create: `test/.../ai/MediumMoveGeneratorTest.java`

- [ ] **Step 1: Write failing test**

```java
package com.flamingo.session.ai;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class MediumMoveGeneratorTest {

    private final MediumMoveGenerator generator = new MediumMoveGenerator();

    @Test
    void takes_winning_move_immediately() {
        // X has (0,0) and (0,1) — can win at (0,2)
        char[][] board = {{'X','X',' '},{'O',' ',' '},{' ',' ','O'}};
        assertThat(generator.generate(board, 'X')).isEqualTo(new int[]{0, 2});
    }

    @Test
    void blocks_opponent_win() {
        // O has (1,0) and (1,1) — X must block at (1,2)
        char[][] board = {{'X',' ',' '},{'O','O',' '},{' ',' ','X'}};
        assertThat(generator.generate(board, 'X')).isEqualTo(new int[]{1, 2});
    }

    @Test
    void prefers_own_win_over_blocking() {
        // X can win at (0,2); O threatens at (2,2) — X should win, not block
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
```

- [ ] **Step 2: Run to confirm failure**

```bash
mvn test -pl game-session-service -Dtest=MediumMoveGeneratorTest
```

Expected: `BUILD FAILURE`

- [ ] **Step 3: Implement `MediumMoveGenerator.java`**

```java
package com.flamingo.session.ai;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Random;

@Component
public class MediumMoveGenerator implements MoveGenerator {

    private final Random random = new Random();

    @Override
    public int[] generate(char[][] board, char player) {
        int[] win = findWinningMove(board, player);
        if (win != null) return win;

        char opponent = player == 'X' ? 'O' : 'X';
        int[] block = findWinningMove(board, opponent);
        if (block != null) return block;

        List<int[]> empty = EasyMoveGenerator.emptyCells(board);
        return empty.get(random.nextInt(empty.size()));
    }

    private int[] findWinningMove(char[][] board, char p) {
        for (int[] cell : EasyMoveGenerator.emptyCells(board)) {
            board[cell[0]][cell[1]] = p;
            boolean wins = checkWin(board, p);
            board[cell[0]][cell[1]] = ' ';
            if (wins) return cell;
        }
        return null;
    }

    private boolean checkWin(char[][] board, char p) {
        for (int i = 0; i < 3; i++) {
            if (board[i][0] == p && board[i][1] == p && board[i][2] == p) return true;
            if (board[0][i] == p && board[1][i] == p && board[2][i] == p) return true;
        }
        return (board[0][0] == p && board[1][1] == p && board[2][2] == p)
            || (board[0][2] == p && board[1][1] == p && board[2][0] == p);
    }
}
```

- [ ] **Step 4: Run tests — confirm pass**

```bash
mvn test -pl game-session-service -Dtest=MediumMoveGeneratorTest
```

Expected: `Tests run: 4, Failures: 0`

- [ ] **Step 5: Commit**

```bash
git add game-session-service/src
git commit -m "feat(session): MediumMoveGenerator — win/block/random strategy"
```

---

## Task 4: HardMoveGenerator — Minimax (TDD)

**Files:**
- Create: `ai/HardMoveGenerator.java`
- Create: `test/.../ai/HardMoveGeneratorTest.java`

- [ ] **Step 1: Write failing test**

```java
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
        // O has (0,1) and (0,2) — X must block at (0,0)
        char[][] board = {{' ','O','O'},{' ','X',' '},{' ',' ','X'}};
        assertThat(generator.generate(board, 'X')).isEqualTo(new int[]{0, 0});
    }

    @Test
    void both_players_hard_always_draw() {
        // Run 3 independent games — minimax is deterministic so 1 is enough,
        // but 3 proves no state leaks between calls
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

    // Minimal win/draw checker — intentionally independent of production code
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
```

- [ ] **Step 2: Run to confirm failure**

```bash
mvn test -pl game-session-service -Dtest=HardMoveGeneratorTest
```

Expected: `BUILD FAILURE`

- [ ] **Step 3: Implement `HardMoveGenerator.java`**

```java
package com.flamingo.session.ai;

import org.springframework.stereotype.Component;

@Component
public class HardMoveGenerator implements MoveGenerator {

    @Override
    public int[] generate(char[][] board, char player) {
        boolean maximizing = player == 'X';
        int bestScore = maximizing ? Integer.MIN_VALUE : Integer.MAX_VALUE;
        int[] bestMove = null;

        for (int[] cell : EasyMoveGenerator.emptyCells(board)) {
            board[cell[0]][cell[1]] = player;
            int score = minimax(board, !maximizing);
            board[cell[0]][cell[1]] = ' ';

            if (maximizing ? score > bestScore : score < bestScore) {
                bestScore = score;
                bestMove = cell;
            }
        }
        return bestMove;
    }

    private int minimax(char[][] board, boolean maximizing) {
        int score = score(board);
        if (score != 0 || EasyMoveGenerator.emptyCells(board).isEmpty()) return score;

        char player = maximizing ? 'X' : 'O';
        int best = maximizing ? Integer.MIN_VALUE : Integer.MAX_VALUE;

        for (int[] cell : EasyMoveGenerator.emptyCells(board)) {
            board[cell[0]][cell[1]] = player;
            int s = minimax(board, !maximizing);
            board[cell[0]][cell[1]] = ' ';
            best = maximizing ? Math.max(best, s) : Math.min(best, s);
        }
        return best;
    }

    private int score(char[][] board) {
        for (int i = 0; i < 3; i++) {
            if (board[i][0] != ' ' && board[i][0] == board[i][1] && board[i][1] == board[i][2])
                return board[i][0] == 'X' ? 10 : -10;
            if (board[0][i] != ' ' && board[0][i] == board[1][i] && board[1][i] == board[2][i])
                return board[0][i] == 'X' ? 10 : -10;
        }
        if (board[0][0] != ' ' && board[0][0] == board[1][1] && board[1][1] == board[2][2])
            return board[0][0] == 'X' ? 10 : -10;
        if (board[0][2] != ' ' && board[0][2] == board[1][1] && board[1][1] == board[2][0])
            return board[0][2] == 'X' ? 10 : -10;
        return 0;
    }
}
```

- [ ] **Step 4: Run tests — confirm pass**

```bash
mvn test -pl game-session-service -Dtest=HardMoveGeneratorTest
```

Expected: `Tests run: 3, Failures: 0`

- [ ] **Step 5: Run all AI tests together**

```bash
mvn test -pl game-session-service -Dtest="EasyMoveGeneratorTest,MediumMoveGeneratorTest,HardMoveGeneratorTest"
```

Expected: all pass.

- [ ] **Step 6: Commit**

```bash
git add game-session-service/src
git commit -m "feat(session): HardMoveGenerator — minimax, always draws against itself"
```

---

## Task 5: MoveGeneratorFactory + Exceptions + DTOs

**Files:**
- Create: `ai/MoveGeneratorFactory.java`
- Create: `exception/SessionNotFoundException.java`
- Create: `exception/SessionAlreadyRunningException.java`
- Create: `exception/GameEngineException.java`
- Create: `exception/GlobalExceptionHandler.java`
- Create: all DTO records

- [ ] **Step 1: Create `MoveGeneratorFactory.java`**

```java
package com.flamingo.session.ai;

import com.flamingo.session.domain.Difficulty;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MoveGeneratorFactory {

    private final EasyMoveGenerator easy;
    private final MediumMoveGenerator medium;
    private final HardMoveGenerator hard;

    public MoveGenerator get(Difficulty difficulty) {
        return switch (difficulty) {
            case EASY   -> easy;
            case MEDIUM -> medium;
            case HARD   -> hard;
        };
    }
}
```

- [ ] **Step 2: Create exceptions**

```java
// exception/SessionNotFoundException.java
package com.flamingo.session.exception;
public class SessionNotFoundException extends RuntimeException {
    public SessionNotFoundException(String id) { super("Session not found: " + id); }
}
```

```java
// exception/SessionAlreadyRunningException.java
package com.flamingo.session.exception;
public class SessionAlreadyRunningException extends RuntimeException {
    public SessionAlreadyRunningException(String id) { super("Session " + id + " is already running"); }
}
```

```java
// exception/GameEngineException.java
package com.flamingo.session.exception;
public class GameEngineException extends RuntimeException {
    public GameEngineException(String message) { super(message); }
}
```

- [ ] **Step 3: Create `GlobalExceptionHandler.java`**

```java
package com.flamingo.session.exception;

import com.flamingo.session.dto.ErrorResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(SessionNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(SessionNotFoundException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
            .body(new ErrorResponse(Instant.now(), 404, e.getMessage()));
    }

    @ExceptionHandler(SessionAlreadyRunningException.class)
    public ResponseEntity<ErrorResponse> handleAlreadyRunning(SessionAlreadyRunningException e) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
            .body(new ErrorResponse(Instant.now(), 409, e.getMessage()));
    }
}
```

- [ ] **Step 4: Create all DTOs**

```java
// dto/ErrorResponse.java
package com.flamingo.session.dto;
import java.time.Instant;
public record ErrorResponse(Instant timestamp, int status, String message) {}
```

```java
// dto/CreateSessionRequest.java
package com.flamingo.session.dto;
import com.flamingo.session.domain.Difficulty;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
public record CreateSessionRequest(
    @NotNull Difficulty difficulty,
    @Min(100) @Max(3000) int moveDelayMs
) {}
```

```java
// dto/SessionResponse.java
package com.flamingo.session.dto;
import com.flamingo.session.domain.*;
import java.time.Instant;
public record SessionResponse(
    String sessionId, String gameId, Difficulty difficulty,
    int moveDelayMs, SessionStatus status, Instant createdAt
) {
    public static SessionResponse from(GameSession s) {
        return new SessionResponse(s.getId(), s.getGameId(), s.getDifficulty(),
            s.getMoveDelayMs(), s.getStatus(), s.getCreatedAt());
    }
}
```

```java
// dto/MoveRecord.java
package com.flamingo.session.dto;
import com.flamingo.session.domain.GameStatus;
import com.flamingo.session.domain.Move;
public record MoveRecord(int moveNumber, char player, int row, int col,
                          String boardState, GameStatus gameStatus) {
    public static MoveRecord from(Move m) {
        return new MoveRecord(m.getMoveNumber(), m.getPlayer(), m.getRow(),
            m.getCol(), m.getBoardState(), m.getGameStatus());
    }
}
```

```java
// dto/SessionDetailResponse.java
package com.flamingo.session.dto;
import com.flamingo.session.domain.*;
import java.time.Instant;
import java.util.List;
public record SessionDetailResponse(
    String sessionId, String gameId, Difficulty difficulty,
    int moveDelayMs, SessionStatus status, Instant createdAt,
    List<MoveRecord> moves
) {
    public static SessionDetailResponse from(GameSession s) {
        return new SessionDetailResponse(
            s.getId(), s.getGameId(), s.getDifficulty(),
            s.getMoveDelayMs(), s.getStatus(), s.getCreatedAt(),
            s.getMoves().stream().map(MoveRecord::from).toList()
        );
    }
}
```

```java
// dto/SseMoveEvent.java
package com.flamingo.session.dto;
import com.flamingo.session.domain.GameStatus;
public record SseMoveEvent(int moveNumber, char player, int row, int col,
                            String[][] board, GameStatus status) {}
```

```java
// dto/SseGameOverEvent.java
package com.flamingo.session.dto;
import com.flamingo.session.domain.GameStatus;
public record SseGameOverEvent(GameStatus status, Character winner,
                                int totalMoves, String[][] board) {}
```

```java
// dto/SseErrorEvent.java
package com.flamingo.session.dto;
public record SseErrorEvent(String message) {}
```

```java
// dto/engine/EngineGameStateResponse.java
package com.flamingo.session.dto.engine;
import com.flamingo.session.domain.GameStatus;
public record EngineGameStateResponse(
    String gameId, String[][] board, GameStatus status,
    Character currentPlayer, Character winner
) {}
```

```java
// dto/engine/EngineMakeMoveRequest.java
package com.flamingo.session.dto.engine;
public record EngineMakeMoveRequest(Character player, int row, int col) {}
```

- [ ] **Step 5: Verify compilation**

```bash
mvn compile -pl game-session-service
```

Expected: `BUILD SUCCESS`

- [ ] **Step 6: Commit**

```bash
git add game-session-service/src
git commit -m "feat(session): MoveGeneratorFactory, exceptions, all DTOs"
```

---

## Task 6: GameEngineClient + SseEmitterRegistry

**Files:**
- Create: `client/GameEngineClient.java`
- Create: `service/SseEmitterRegistry.java`

- [ ] **Step 1: Create `GameEngineClient.java`**

```java
package com.flamingo.session.client;

import com.flamingo.session.dto.engine.EngineMakeMoveRequest;
import com.flamingo.session.dto.engine.EngineGameStateResponse;
import com.flamingo.session.exception.GameEngineException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class GameEngineClient {

    private final RestClient restClient;

    public GameEngineClient(@Value("${game.engine.url}") String engineUrl) {
        this.restClient = RestClient.builder()
            .baseUrl(engineUrl)
            .build();
    }

    public EngineGameStateResponse createGame() {
        return restClient.post()
            .uri("/games")
            .retrieve()
            .onStatus(status -> !status.is2xxSuccessful(),
                (req, res) -> { throw new GameEngineException("Engine error on createGame: " + res.getStatusCode()); })
            .body(EngineGameStateResponse.class);
    }

    public EngineGameStateResponse getGame(String gameId) {
        return restClient.get()
            .uri("/games/{id}", gameId)
            .retrieve()
            .onStatus(status -> !status.is2xxSuccessful(),
                (req, res) -> { throw new GameEngineException("Engine error on getGame: " + res.getStatusCode()); })
            .body(EngineGameStateResponse.class);
    }

    public EngineGameStateResponse makeMove(String gameId, char player, int row, int col) {
        return restClient.post()
            .uri("/games/{id}/move", gameId)
            .body(new EngineMakeMoveRequest(player, row, col))
            .retrieve()
            .onStatus(status -> !status.is2xxSuccessful(),
                (req, res) -> { throw new GameEngineException("Engine error on makeMove: " + res.getStatusCode()); })
            .body(EngineGameStateResponse.class);
    }
}
```

- [ ] **Step 2: Create `SseEmitterRegistry.java`**

```java
package com.flamingo.session.service;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class SseEmitterRegistry {

    private final ConcurrentHashMap<String, SseEmitter> emitters = new ConcurrentHashMap<>();

    public SseEmitter register(String sessionId) {
        SseEmitter emitter = new SseEmitter(300_000L); // 5 min timeout
        emitters.put(sessionId, emitter);
        emitter.onCompletion(() -> emitters.remove(sessionId));
        emitter.onTimeout(()   -> emitters.remove(sessionId));
        emitter.onError(e      -> emitters.remove(sessionId));
        return emitter;
    }

    public void send(String sessionId, String eventName, Object data) {
        SseEmitter emitter = emitters.get(sessionId);
        if (emitter == null) return;
        try {
            emitter.send(SseEmitter.event()
                .name(eventName)
                .data(data, MediaType.APPLICATION_JSON));
        } catch (IOException e) {
            emitters.remove(sessionId);
        }
    }

    public void complete(String sessionId) {
        SseEmitter emitter = emitters.remove(sessionId);
        if (emitter != null) emitter.complete();
    }

    public void completeWithError(String sessionId, Throwable t) {
        SseEmitter emitter = emitters.remove(sessionId);
        if (emitter != null) emitter.completeWithError(t);
    }
}
```

- [ ] **Step 3: Verify compilation**

```bash
mvn compile -pl game-session-service
```

Expected: `BUILD SUCCESS`

- [ ] **Step 4: Commit**

```bash
git add game-session-service/src
git commit -m "feat(session): GameEngineClient (RestClient) and SseEmitterRegistry"
```

---

## Task 7: SessionService

**Files:**
- Create: `service/SessionService.java`

- [ ] **Step 1: Create `SessionService.java`**

```java
package com.flamingo.session.service;

import com.flamingo.session.client.GameEngineClient;
import com.flamingo.session.domain.*;
import com.flamingo.session.dto.SessionDetailResponse;
import com.flamingo.session.dto.engine.EngineGameStateResponse;
import com.flamingo.session.exception.SessionAlreadyRunningException;
import com.flamingo.session.exception.SessionNotFoundException;
import com.flamingo.session.repository.MoveRepository;
import com.flamingo.session.repository.SessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SessionService {

    private final SessionRepository sessionRepository;
    private final MoveRepository moveRepository;
    private final GameEngineClient gameEngineClient;

    @Transactional
    public GameSession createSession(Difficulty difficulty, int moveDelayMs) {
        EngineGameStateResponse game = gameEngineClient.createGame();
        GameSession session = new GameSession();
        session.setId(UUID.randomUUID().toString());
        session.setGameId(game.gameId());
        session.setDifficulty(difficulty);
        session.setMoveDelayMs(moveDelayMs);
        session.setStatus(SessionStatus.CREATED);
        return sessionRepository.save(session);
    }

    @Transactional
    public void markRunning(String sessionId) {
        GameSession session = getOrThrow(sessionId);
        if (session.getStatus() == SessionStatus.RUNNING) {
            throw new SessionAlreadyRunningException(sessionId);
        }
        session.setStatus(SessionStatus.RUNNING);
        sessionRepository.save(session);
    }

    @Transactional
    public void persistMove(String sessionId, int moveNumber, char player,
                             int row, int col, String boardState, GameStatus gameStatus) {
        GameSession session = sessionRepository.getReferenceById(sessionId);
        Move move = new Move();
        move.setSession(session);
        move.setMoveNumber(moveNumber);
        move.setPlayer(player);
        move.setRow(row);
        move.setCol(col);
        move.setBoardState(boardState);
        move.setGameStatus(gameStatus);
        move.setPlayedAt(Instant.now());
        moveRepository.save(move);
    }

    @Transactional
    public void markFinished(String sessionId) {
        GameSession session = getOrThrow(sessionId);
        session.setStatus(SessionStatus.FINISHED);
        sessionRepository.save(session);
    }

    @Transactional(readOnly = true)
    public GameSession getOrThrow(String sessionId) {
        return sessionRepository.findById(sessionId)
            .orElseThrow(() -> new SessionNotFoundException(sessionId));
    }

    @Transactional(readOnly = true)
    public SessionDetailResponse getDetail(String sessionId) {
        return SessionDetailResponse.from(
            sessionRepository.findByIdWithMoves(sessionId)
                .orElseThrow(() -> new SessionNotFoundException(sessionId))
        );
    }
}
```

- [ ] **Step 2: Verify compilation**

```bash
mvn compile -pl game-session-service
```

Expected: `BUILD SUCCESS`

- [ ] **Step 3: Commit**

```bash
git add game-session-service/src
git commit -m "feat(session): SessionService — create, markRunning, persistMove, markFinished, getDetail"
```

---

## Task 8: SimulationService + SessionController

**Files:**
- Create: `service/SimulationService.java`
- Create: `controller/SessionController.java`

- [ ] **Step 1: Create `SimulationService.java`**

```java
package com.flamingo.session.service;

import com.flamingo.session.ai.MoveGenerator;
import com.flamingo.session.ai.MoveGeneratorFactory;
import com.flamingo.session.client.GameEngineClient;
import com.flamingo.session.domain.GameSession;
import com.flamingo.session.domain.GameStatus;
import com.flamingo.session.dto.SseErrorEvent;
import com.flamingo.session.dto.SseGameOverEvent;
import com.flamingo.session.dto.SseMoveEvent;
import com.flamingo.session.dto.engine.EngineGameStateResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SimulationService {

    private final SessionService sessionService;
    private final GameEngineClient gameEngineClient;
    private final MoveGeneratorFactory moveGeneratorFactory;
    private final SseEmitterRegistry sseEmitterRegistry;

    @Async("simulationExecutor")
    public void simulate(String sessionId) {
        try {
            GameSession session = sessionService.getOrThrow(sessionId);
            MoveGenerator generator = moveGeneratorFactory.get(session.getDifficulty());

            EngineGameStateResponse state = gameEngineClient.getGame(session.getGameId());
            int moveNumber = 0;

            while (state.status() == GameStatus.IN_PROGRESS) {
                char player = state.currentPlayer();
                char[][] board = toCharBoard(state.board());
                int[] move = generator.generate(board, player);

                state = gameEngineClient.makeMove(session.getGameId(), player, move[0], move[1]);
                moveNumber++;

                sessionService.persistMove(sessionId, moveNumber, player, move[0], move[1],
                    flatten(state.board()), state.status());

                sseEmitterRegistry.send(sessionId, "move",
                    new SseMoveEvent(moveNumber, player, move[0], move[1], state.board(), state.status()));

                if (state.status() != GameStatus.IN_PROGRESS) break;

                Thread.sleep(session.getMoveDelayMs());
            }

            sseEmitterRegistry.send(sessionId, "game-over",
                new SseGameOverEvent(state.status(), state.winner(), moveNumber, state.board()));
            sessionService.markFinished(sessionId);
            sseEmitterRegistry.complete(sessionId);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            sseEmitterRegistry.send(sessionId, "error", new SseErrorEvent("Simulation interrupted"));
            sseEmitterRegistry.completeWithError(sessionId, e);
        } catch (Exception e) {
            sseEmitterRegistry.send(sessionId, "error", new SseErrorEvent(e.getMessage()));
            sseEmitterRegistry.completeWithError(sessionId, e);
        }
    }

    private char[][] toCharBoard(String[][] board) {
        char[][] result = new char[3][3];
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 3; c++)
                result[r][c] = board[r][c].charAt(0);
        return result;
    }

    private String flatten(String[][] board) {
        StringBuilder sb = new StringBuilder(9);
        for (String[] row : board) for (String cell : row) sb.append(cell);
        return sb.toString();
    }
}
```

- [ ] **Step 2: Create `SessionController.java`**

```java
package com.flamingo.session.controller;

import com.flamingo.session.domain.GameSession;
import com.flamingo.session.dto.CreateSessionRequest;
import com.flamingo.session.dto.SessionDetailResponse;
import com.flamingo.session.dto.SessionResponse;
import com.flamingo.session.service.SessionService;
import com.flamingo.session.service.SimulationService;
import com.flamingo.session.service.SseEmitterRegistry;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/sessions")
@CrossOrigin(origins = "http://localhost:8080")
@RequiredArgsConstructor
public class SessionController {

    private final SessionService sessionService;
    private final SimulationService simulationService;
    private final SseEmitterRegistry sseEmitterRegistry;

    @PostMapping
    public ResponseEntity<SessionResponse> create(@RequestBody @Valid CreateSessionRequest request) {
        GameSession session = sessionService.createSession(request.difficulty(), request.moveDelayMs());
        return ResponseEntity.status(HttpStatus.CREATED).body(SessionResponse.from(session));
    }

    @PostMapping("/{sessionId}/simulate")
    public ResponseEntity<Void> simulate(@PathVariable String sessionId) {
        sessionService.markRunning(sessionId);
        simulationService.simulate(sessionId);
        return ResponseEntity.accepted().build();
    }

    @GetMapping(value = "/{sessionId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable String sessionId) {
        sessionService.getOrThrow(sessionId); // throws 404 if not found
        return sseEmitterRegistry.register(sessionId);
    }

    @GetMapping("/{sessionId}")
    public SessionDetailResponse get(@PathVariable String sessionId) {
        return sessionService.getDetail(sessionId);
    }
}
```

- [ ] **Step 3: Verify compilation**

```bash
mvn compile -pl game-session-service
```

Expected: `BUILD SUCCESS`

- [ ] **Step 4: Commit**

```bash
git add game-session-service/src
git commit -m "feat(session): SimulationService (@Async) and SessionController — REST + SSE"
```

---

## Task 9: SessionControllerIT — REST scenarios (Testcontainers + WireMock)

**Files:**
- Create: `test/.../controller/SessionControllerIT.java`

- [ ] **Step 1: Write integration test**

```java
package com.flamingo.session.controller;

import com.flamingo.session.domain.Difficulty;
import com.flamingo.session.domain.SessionStatus;
import com.flamingo.session.dto.CreateSessionRequest;
import com.flamingo.session.dto.SessionDetailResponse;
import com.flamingo.session.dto.SessionResponse;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class SessionControllerIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    static WireMockServer wireMock;

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("game.engine.url", () -> "http://localhost:" + wireMock.port());
    }

    @BeforeAll
    static void startWireMock() {
        wireMock = new WireMockServer(WireMockConfiguration.wireMockConfig().dynamicPort());
        wireMock.start();
    }

    @AfterAll
    static void stopWireMock() { wireMock.stop(); }

    @BeforeEach
    void reset() { wireMock.resetAll(); }

    @Autowired
    private TestRestTemplate rest;

    // ── helpers ──────────────────────────────────────────────────────────────

    private void stubCreateGame(String gameId) {
        wireMock.stubFor(post(urlEqualTo("/games"))
            .willReturn(aResponse().withStatus(201)
                .withHeader("Content-Type", "application/json")
                .withBody(emptyBoardJson(gameId))));
    }

    private String emptyBoardJson(String gameId) {
        return """
            {"gameId":"%s",
             "board":[[" "," "," "],[" "," "," "],[" "," "," "]],
             "status":"IN_PROGRESS","currentPlayer":"X","winner":null}
            """.formatted(gameId);
    }

    // ── tests ─────────────────────────────────────────────────────────────────

    @Test
    void createSession_returns201_and_stores_gameId() {
        stubCreateGame("engine-game-1");
        CreateSessionRequest req = new CreateSessionRequest(Difficulty.EASY, 500);

        ResponseEntity<SessionResponse> res =
            rest.postForEntity("/sessions", req, SessionResponse.class);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(res.getBody().gameId()).isEqualTo("engine-game-1");
        assertThat(res.getBody().difficulty()).isEqualTo(Difficulty.EASY);
        assertThat(res.getBody().status()).isEqualTo(SessionStatus.CREATED);
        assertThat(res.getBody().sessionId()).isNotBlank();
    }

    @Test
    void simulate_returns202() {
        stubCreateGame("engine-game-2");
        String sessionId = createSession(Difficulty.EASY);

        ResponseEntity<Void> res = rest.postForEntity(
            "/sessions/" + sessionId + "/simulate", null, Void.class);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
    }

    @Test
    void simulate_unknown_session_returns404() {
        ResponseEntity<String> res = rest.postForEntity(
            "/sessions/no-such-id/simulate", null, String.class);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void getSession_returns_session_detail() {
        stubCreateGame("engine-game-3");
        String sessionId = createSession(Difficulty.HARD);

        ResponseEntity<SessionDetailResponse> res =
            rest.getForEntity("/sessions/" + sessionId, SessionDetailResponse.class);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(res.getBody().sessionId()).isEqualTo(sessionId);
        assertThat(res.getBody().difficulty()).isEqualTo(Difficulty.HARD);
        assertThat(res.getBody().moves()).isEmpty();
    }

    @Test
    void getSession_unknown_returns404() {
        ResponseEntity<String> res = rest.getForEntity("/sessions/unknown", String.class);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void simulate_already_running_returns409() throws InterruptedException {
        stubCreateGame("engine-game-4");
        // Stub a slow game so the first simulate is still running
        wireMock.stubFor(get(urlMatching("/games/.*"))
            .willReturn(aResponse().withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody(emptyBoardJson("engine-game-4"))
                .withFixedDelay(5000))); // 5s delay keeps simulate running

        String sessionId = createSession(Difficulty.EASY);
        rest.postForEntity("/sessions/" + sessionId + "/simulate", null, Void.class);
        Thread.sleep(100); // let markRunning commit

        ResponseEntity<String> res = rest.postForEntity(
            "/sessions/" + sessionId + "/simulate", null, String.class);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    private String createSession(Difficulty difficulty) {
        return rest.postForObject("/sessions",
            new CreateSessionRequest(difficulty, 100), SessionResponse.class).sessionId();
    }
}
```

- [ ] **Step 2: Run integration tests**

```bash
mvn test -pl game-session-service -Dtest=SessionControllerIT
```

Expected: `Tests run: 6, Failures: 0` (first run pulls postgres:16-alpine, ~30s)

- [ ] **Step 3: Commit**

```bash
git add game-session-service/src
git commit -m "test(session): SessionControllerIT — 6 REST scenarios with WireMock + Testcontainers"
```

---

## Task 10: SseStreamIT — full game flow over SSE

**Files:**
- Create: `test/.../controller/SseStreamIT.java`

- [ ] **Step 1: Write SSE integration test**

```java
package com.flamingo.session.controller;

import com.flamingo.session.domain.Difficulty;
import com.flamingo.session.domain.SessionStatus;
import com.flamingo.session.dto.CreateSessionRequest;
import com.flamingo.session.dto.SessionDetailResponse;
import com.flamingo.session.dto.SessionResponse;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.reactive.function.client.WebClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class SseStreamIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    static WireMockServer wireMock;

    @LocalServerPort
    int port;

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        wireMock = new WireMockServer(WireMockConfiguration.wireMockConfig().dynamicPort());
        wireMock.start();
        r.add("game.engine.url", () -> "http://localhost:" + wireMock.port());
    }

    @AfterAll
    static void stopWireMock() { wireMock.stop(); }

    @BeforeEach
    void reset() { wireMock.resetAll(); }

    @Autowired
    TestRestTemplate rest;

    // ── helpers ──────────────────────────────────────────────────────────────

    // Stubs a 5-move X-wins game (X takes top row, O takes middle row first two cells)
    private static final String GID = "sse-game-id";

    private void stubXWinsIn5() {
        // Create game
        wireMock.stubFor(post(urlEqualTo("/games"))
            .willReturn(okJson(state(GID, "         ", "IN_PROGRESS", "X", null))));

        // Initial GET
        wireMock.stubFor(get(urlEqualTo("/games/" + GID))
            .willReturn(okJson(state(GID, "         ", "IN_PROGRESS", "X", null))));

        // 5 sequential move responses via WireMock scenarios
        String sc = "xwins5";
        wireMock.stubFor(post(urlEqualTo("/games/" + GID + "/move"))
            .inScenario(sc).whenScenarioStateIs(Scenario.STARTED)
            .willReturn(okJson(state(GID, "X        ", "IN_PROGRESS", "O", null)))
            .willSetStateTo("s2"));
        wireMock.stubFor(post(urlEqualTo("/games/" + GID + "/move"))
            .inScenario(sc).whenScenarioStateIs("s2")
            .willReturn(okJson(state(GID, "X   O    ", "IN_PROGRESS", "X", null)))
            .willSetStateTo("s3"));
        wireMock.stubFor(post(urlEqualTo("/games/" + GID + "/move"))
            .inScenario(sc).whenScenarioStateIs("s3")
            .willReturn(okJson(state(GID, "XX  O    ", "IN_PROGRESS", "O", null)))
            .willSetStateTo("s4"));
        wireMock.stubFor(post(urlEqualTo("/games/" + GID + "/move"))
            .inScenario(sc).whenScenarioStateIs("s4")
            .willReturn(okJson(state(GID, "XX  OO   ", "IN_PROGRESS", "X", null)))
            .willSetStateTo("s5"));
        wireMock.stubFor(post(urlEqualTo("/games/" + GID + "/move"))
            .inScenario(sc).whenScenarioStateIs("s5")
            .willReturn(okJson(state(GID, "XXXOO    ", "X_WINS", null, "X"))));
    }

    private String state(String gid, String flat, String status, String cp, String winner) {
        String b = flat;
        return """
            {"gameId":"%s",
             "board":[["%s","%s","%s"],["%s","%s","%s"],["%s","%s","%s"]],
             "status":"%s",
             "currentPlayer":%s,
             "winner":%s}
            """.formatted(gid,
                b.charAt(0), b.charAt(1), b.charAt(2),
                b.charAt(3), b.charAt(4), b.charAt(5),
                b.charAt(6), b.charAt(7), b.charAt(8),
                status,
                cp == null ? "null" : "\"" + cp + "\"",
                winner == null ? "null" : "\"" + winner + "\"");
    }

    // ── test ─────────────────────────────────────────────────────────────────

    @Test
    void full_game_sse_stream_delivers_5_moves_then_game_over() {
        stubXWinsIn5();

        // 1. Create session with moveDelayMs=0 so simulation is instant
        String sessionId = rest.postForObject("/sessions",
            new CreateSessionRequest(Difficulty.EASY, 100),
            SessionResponse.class).sessionId();

        // 2. Subscribe to SSE stream
        WebClient client = WebClient.create("http://localhost:" + port);
        Flux<ServerSentEvent<String>> stream = client.get()
            .uri("/sessions/{id}/stream", sessionId)
            .retrieve()
            .bodyToFlux(new ParameterizedTypeReference<ServerSentEvent<String>>() {});

        // Collect events asynchronously before triggering simulate
        var events = stream
            .takeUntil(e -> "game-over".equals(e.event()))
            .collectList()
            .toFuture();

        // 3. Trigger simulation (non-blocking — returns 202)
        rest.postForEntity("/sessions/" + sessionId + "/simulate", null, Void.class);

        // 4. Wait for game-over (max 15s)
        List<ServerSentEvent<String>> received = events.join();

        // 5. Assert
        long moveCount = received.stream().filter(e -> "move".equals(e.event())).count();
        long gameOverCount = received.stream().filter(e -> "game-over".equals(e.event())).count();

        assertThat(moveCount).isEqualTo(5);
        assertThat(gameOverCount).isEqualTo(1);
        assertThat(received.getLast().event()).isEqualTo("game-over");
        assertThat(received.getLast().data()).contains("X_WINS");

        // 6. Verify DB state
        SessionDetailResponse detail = rest.getForObject(
            "/sessions/" + sessionId, SessionDetailResponse.class);
        assertThat(detail.status()).isEqualTo(SessionStatus.FINISHED);
        assertThat(detail.moves()).hasSize(5);
    }
}
```

- [ ] **Step 2: Run SSE test**

```bash
mvn test -pl game-session-service -Dtest=SseStreamIT
```

Expected: `Tests run: 1, Failures: 0`

- [ ] **Step 3: Run all session service tests**

```bash
mvn test -pl game-session-service
```

Expected: all pass (AI unit tests + 2 IT classes)

- [ ] **Step 4: Commit**

```bash
git add game-session-service/src
git commit -m "test(session): SseStreamIT — full 5-move X-wins game over SSE verified end-to-end"
```
