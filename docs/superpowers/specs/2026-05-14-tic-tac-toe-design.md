# Distributed Tic Tac Toe — Design Spec

**Date:** 2026-05-14  
**Stack:** Java 17 · Spring Boot 3.x · PostgreSQL 16 · Maven multi-module · Docker Compose  

---

## 1. Overview

Three Spring Boot services form a distributed Tic Tac Toe system where games are played fully automatically. The Game Session Service generates moves using a configurable AI strategy and streams each move to the browser in real time via Server-Sent Events (SSE). The Game Engine Service owns all game logic and state. The UI Service serves a static single-page application.

---

## 2. Architecture

```
Browser (:8080)
  │
  ├── ① POST /sessions {difficulty, moveDelayMs}
  ├── ② GET  /sessions/{id}/stream   (EventSource — SSE)
  └── ③ POST /sessions/{id}/simulate (202 Accepted → kicks @Async task)

game-session-service (:8082)          game-engine-service (:8081)
  │  @Async simulation loop:               │
  │  generateMove(difficulty)              │
  ├──── POST /games/{id}/move ────────────▶│
  │◀─── {board, status} ──────────────────│
  └──── SSE "move" event ──────────────▶ Browser
  └──── SSE "game-over" event ─────────▶ Browser
```

**SSE emitters are in-memory only** (`ConcurrentHashMap<String, SseEmitter>`) — they are live HTTP connection objects and cannot be stored in PostgreSQL. All other state (sessions, moves, games) goes to PostgreSQL.

---

## 3. Maven Module Layout

```
flamingo/                          ← parent pom.xml (Spring Boot 3.x BOM, Java 17)
├── game-engine-service/           ← port 8081
│   ├── pom.xml
│   └── src/main/java/.../engine/
├── game-session-service/          ← port 8082
│   ├── pom.xml
│   └── src/main/java/.../session/
├── ui-service/                    ← port 8080
│   ├── pom.xml
│   └── src/main/resources/static/
├── docker-compose.yml
└── init-db.sql
```

**Parent POM** manages: Spring Boot BOM, Java 17 compiler plugin, Lombok, Jackson, Spring Boot Starter Web, Spring Boot Starter Data JPA, PostgreSQL driver, Flyway, Spring Boot Starter Test, Testcontainers, WireMock.

---

## 4. Service Specifications

### 4.1 game-engine-service (:8081)

**Responsibility:** Pure game logic. No AI, no SSE, no knowledge of clients.

**Components:**
- `GameController` — REST endpoints
- `GameService` — orchestrates create/move/get
- `WinDetector` — checks rows, columns, diagonals, draw
- `MoveValidator` — validates legality of a move
- `BoardConverter` — converts `char[3][3]` ↔ `VARCHAR(9)` (flattened row-by-row, space for empty)
- `GameRepository` — Spring Data JPA
- `Game` entity

**Key Endpoints:**

| Method | Path | Body | Response | Errors |
|--------|------|------|----------|--------|
| POST | `/games` | — | `201 GameStateResponse` | — |
| POST | `/games/{gameId}/move` | `{player, row, col}` | `200 GameStateResponse` | 400 invalid, 404 not found, 409 game over |
| GET | `/games/{gameId}` | — | `200 GameStateResponse` | 404 not found |

**`GameStateResponse`:**
```json
{
  "gameId": "uuid",
  "board": [["X"," ","O"],["X"," "," "],[" ","O"," "]],
  "status": "IN_PROGRESS",
  "currentPlayer": "O",
  "winner": null
}
```

**`GameStatus` enum:** `IN_PROGRESS`, `X_WINS`, `O_WINS`, `DRAW`

**Win detection:** After each move, check all 3 rows, 3 columns, 2 diagonals. If all 9 cells filled with no winner → `DRAW`.

**Error handling:** `@RestControllerAdvice` maps `GameNotFoundException` → 404, `InvalidMoveException` → 400, `GameAlreadyOverException` → 409. Each error response: `{timestamp, status, message}`.

---

### 4.2 game-session-service (:8082)

**Responsibility:** Session lifecycle, AI move generation, async simulation loop, SSE event broadcasting, move history persistence.

**Components:**
- `SessionController` — REST + SSE endpoints
- `SessionService` — create session, start simulation, query
- `SimulationService` — `@Async` loop, calls game engine, emits SSE events
- `MoveGeneratorFactory` — returns the correct `MoveGenerator` for the difficulty
- `EasyMoveGenerator` — random empty cell
- `MediumMoveGenerator` — win > block > random
- `HardMoveGenerator` — minimax (depth-limited to 9 — board is tiny)
- `GameEngineClient` — `RestClient`-based HTTP client to game-engine-service
- `SseEmitterRegistry` — in-memory `ConcurrentHashMap<String, SseEmitter>` with lifecycle callbacks
- `SessionRepository`, `MoveRepository` — Spring Data JPA
- `GameSession`, `Move` entities

**Key Endpoints:**

| Method | Path | Body | Response | Errors |
|--------|------|------|----------|--------|
| POST | `/sessions` | `{difficulty, moveDelayMs}` | `201 SessionResponse` | 400 invalid input |
| POST | `/sessions/{id}/simulate` | — | `202 Accepted` | 404, 409 already running |
| GET | `/sessions/{id}/stream` | — | `200 text/event-stream` | 404 |
| GET | `/sessions/{id}` | — | `200 SessionDetailResponse` | 404 |

**`CreateSessionRequest` validation:**
- `difficulty`: must be `EASY`, `MEDIUM`, or `HARD`
- `moveDelayMs`: `@Min(100) @Max(3000)`

**SSE Event Types:**
```
event: move
data: {"moveNumber":3,"player":"X","row":1,"col":1,"board":[...],"status":"IN_PROGRESS"}

event: game-over
data: {"status":"X_WINS","winner":"X","totalMoves":5,"board":[...]}

event: error
data: {"message":"..."}
```

**Simulation loop (`@Async`):**
```
1. update session status → RUNNING (persist)
2. fetch current board from engine: GET /games/{gameId}
3. loop while gameState.status == IN_PROGRESS:
   a. currentPlayer = gameState.currentPlayer  ← engine is source of truth for turn order
   b. generate move: MoveGeneratorFactory.get(difficulty).generate(board, currentPlayer)
   c. POST /games/{gameId}/move {player=currentPlayer, row, col} → receive gameState
   d. persist Move entity
   e. emit SSE "move" event with updated board + status
   f. Thread.sleep(moveDelayMs)
4. emit SSE "game-over" event
5. update session status → FINISHED (persist)
6. SseEmitterRegistry.complete(sessionId)
```

**`SseEmitterRegistry`:** `SseEmitter` timeout set to 300 000 ms (5 min). On `onCompletion`/`onTimeout`/`onError` callbacks: remove from map. `send()` wraps in try-catch and removes on `IOException`.

**`@Async` configuration:** `ThreadPoolTaskExecutor`, `corePoolSize=5`, `maxPoolSize=10`, `queueCapacity=25`, thread name prefix `simulation-`. Bean name `simulationExecutor`.

**`GameEngineClient`:** Configured via `game.engine.url` property. Uses `RestClient` with default `ConnectTimeout=5s`, `ReadTimeout=10s`. Throws `GameEngineException` (runtime) on non-2xx → triggers SSE error event.

**CORS:** `@CrossOrigin(origins = "http://localhost:8080")` on `SessionController` — allows the UI service to call session service directly from the browser.

---

### 4.3 ui-service (:8080)

**Responsibility:** Serve static files only. Zero Spring MVC controllers.

**File structure:**
```
src/main/resources/static/
├── index.html
├── style.css
└── app.js
```

**`index.html` layout (two-column):**
- Left panel: difficulty buttons (Easy/Medium/Hard toggle), delay slider (100–3000ms with live value display), Start Simulation button, status badge, SSE connection indicator (pulsing dot)
- Right panel: 3×3 board grid, move history log (scrollable)

**`app.js` flow:**
```
1. User selects difficulty + delay, clicks "Start Simulation"
2. POST http://localhost:8082/sessions {difficulty, moveDelayMs}
   → receive {sessionId}
3. open EventSource("http://localhost:8082/sessions/{sessionId}/stream")
4. POST http://localhost:8082/sessions/{sessionId}/simulate
5. on SSE "move" event: update board cells, append to move log
6. on SSE "game-over" event: highlight winning cells, show winner banner,
   re-enable Start button
7. on SSE error / EventSource onerror: show error message, close stream
```

**Board rendering:** 3×3 CSS grid. `X` cells blue (`#38bdf8`), `O` cells pink (`#f472b6`). On `game-over`, winning cells get green highlight. Row/col indices 0-based, mapped directly from SSE event data.

---

## 5. Data Model

### 5.1 game-engine-service — `game_engine_db`

**Entity: `Game`**
```java
@Entity @Table(name = "games")
public class Game {
    @Id private String id;                          // UUID string
    @Column(length = 9) private String boardState;  // "XO X O  " flattened
    private Character currentPlayer;               // null when game over
    @Enumerated(EnumType.STRING) private GameStatus status;
    @CreationTimestamp private Instant createdAt;
    @UpdateTimestamp  private Instant updatedAt;
}
```

**Flyway `V1__create_games.sql`:**
```sql
CREATE TABLE games (
    id            VARCHAR(36) PRIMARY KEY,
    board_state   VARCHAR(9)  NOT NULL,
    current_player CHAR(1),
    status        VARCHAR(20) NOT NULL,
    created_at    TIMESTAMP   NOT NULL DEFAULT NOW(),
    updated_at    TIMESTAMP   NOT NULL DEFAULT NOW()
);
```

### 5.2 game-session-service — `game_session_db`

**Entity: `GameSession`**
```java
@Entity @Table(name = "sessions")
public class GameSession {
    @Id private String id;
    private String gameId;  // no FK — different database
    @Enumerated(EnumType.STRING) private Difficulty difficulty;
    private int moveDelayMs;
    @Enumerated(EnumType.STRING) private SessionStatus status;
    @OneToMany(mappedBy = "session", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<Move> moves = new ArrayList<>();
    @CreationTimestamp private Instant createdAt;
}
```

**Entity: `Move`**
```java
@Entity @Table(name = "moves")
public class Move {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne @JoinColumn(name = "session_id") private GameSession session;
    private int moveNumber;
    private char player;
    @Column(name = "row_pos") private int row;  // column alias avoids SQL reserved word "row"
    @Column(name = "col_pos") private int col;  // Java field is "col", DB column is "col_pos"
    @Column(length = 9) private String boardState;
    @Enumerated(EnumType.STRING) private GameStatus gameStatus;
    private Instant playedAt;
}
```
DTOs (`MoveRecord`, SSE event data) use `row` and `col` as JSON field names — matching the Java fields, not the DB column names.

**Flyway `V1__create_sessions_and_moves.sql`:**
```sql
CREATE TABLE sessions (
    id            VARCHAR(36) PRIMARY KEY,
    game_id       VARCHAR(36) NOT NULL,
    difficulty    VARCHAR(20) NOT NULL,
    move_delay_ms INTEGER     NOT NULL,
    status        VARCHAR(20) NOT NULL,
    created_at    TIMESTAMP   NOT NULL DEFAULT NOW()
);

CREATE TABLE moves (
    id           BIGSERIAL    PRIMARY KEY,
    session_id   VARCHAR(36)  NOT NULL REFERENCES sessions(id),
    move_number  INTEGER      NOT NULL,
    player       CHAR(1)      NOT NULL,
    row_pos      INTEGER      NOT NULL,
    col_pos      INTEGER      NOT NULL,
    board_state  VARCHAR(9)   NOT NULL,
    game_status  VARCHAR(20)  NOT NULL,
    played_at    TIMESTAMP    NOT NULL DEFAULT NOW()
);
```

**Enums:**
- `GameStatus`: `IN_PROGRESS`, `X_WINS`, `O_WINS`, `DRAW`
- `Difficulty`: `EASY`, `MEDIUM`, `HARD`
- `SessionStatus`: `CREATED`, `RUNNING`, `FINISHED`

---

## 6. Infrastructure

### 6.1 Docker Compose (two run modes)

**Mode 1 — Dev (Postgres only):**
```bash
docker compose up postgres -d
mvn spring-boot:run -pl game-engine-service
mvn spring-boot:run -pl game-session-service
mvn spring-boot:run -pl ui-service
```

**Mode 2 — Full Docker:**
```bash
docker compose --profile full up --build
```

**`docker-compose.yml` (root):**
```yaml
services:
  postgres:
    image: postgres:16-alpine
    environment: { POSTGRES_USER: flamingo, POSTGRES_PASSWORD: flamingo }
    ports: ["5432:5432"]
    volumes:
      - postgres_data:/var/lib/postgresql/data
      - ./init-db.sql:/docker-entrypoint-initdb.d/init-db.sql
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U flamingo"]
      interval: 5s
      timeout: 5s
      retries: 5

  game-engine-service:
    build: { context: ., dockerfile: game-engine-service/Dockerfile }
    profiles: ["full"]
    ports: ["8081:8081"]
    environment:
      SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/game_engine_db
      SPRING_DATASOURCE_USERNAME: flamingo
      SPRING_DATASOURCE_PASSWORD: flamingo
    depends_on: { postgres: { condition: service_healthy } }
    restart: on-failure

  game-session-service:
    build: { context: ., dockerfile: game-session-service/Dockerfile }
    profiles: ["full"]
    ports: ["8082:8082"]
    environment:
      SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/game_session_db
      SPRING_DATASOURCE_USERNAME: flamingo
      SPRING_DATASOURCE_PASSWORD: flamingo
      GAME_ENGINE_URL: http://game-engine-service:8081
    depends_on: { postgres: { condition: service_healthy } }
    restart: on-failure

  ui-service:
    build: { context: ., dockerfile: ui-service/Dockerfile }
    profiles: ["full"]
    ports: ["8080:8080"]
    depends_on: [game-session-service]

volumes:
  postgres_data:
```

**`init-db.sql`:**
```sql
CREATE DATABASE game_engine_db;
CREATE DATABASE game_session_db;
```

### 6.2 Dockerfiles (multi-stage, one per service)

All three follow the same pattern (shown for game-engine-service):
```dockerfile
FROM maven:3.9-eclipse-temurin-17-alpine AS build
WORKDIR /app
COPY pom.xml ./
COPY game-engine-service/pom.xml  ./game-engine-service/
COPY game-session-service/pom.xml ./game-session-service/
COPY ui-service/pom.xml           ./ui-service/
RUN mvn dependency:go-offline -pl game-engine-service -am -q
COPY game-engine-service/src ./game-engine-service/src
RUN mvn package -pl game-engine-service -am -DskipTests

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/game-engine-service/target/*.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
```

Build context is the repo root so the parent POM is accessible. `-am` ensures the parent and any shared modules are also built.

### 6.3 application.properties defaults

**game-engine-service:**
```properties
server.port=8081
spring.datasource.url=jdbc:postgresql://localhost:5432/game_engine_db
spring.datasource.username=flamingo
spring.datasource.password=flamingo
spring.jpa.hibernate.ddl-auto=validate
spring.flyway.enabled=true
spring.jpa.open-in-view=false
```

**game-session-service:**
```properties
server.port=8082
spring.datasource.url=jdbc:postgresql://localhost:5432/game_session_db
spring.datasource.username=flamingo
spring.datasource.password=flamingo
spring.jpa.hibernate.ddl-auto=validate
spring.flyway.enabled=true
spring.jpa.open-in-view=false
game.engine.url=http://localhost:8081
simulation.executor.core-pool-size=5
simulation.executor.max-pool-size=10
```

**ui-service:**
```properties
server.port=8080
```

---

## 7. Move Generation Algorithms

### 7.1 EASY — Random
Pick a random cell from the list of unoccupied cells.

### 7.2 MEDIUM — Smart Random
```
1. For each empty cell: if placing currentPlayer there wins → take it
2. For each empty cell: if placing opponent there wins → block it
3. Otherwise: pick random empty cell
```

### 7.3 HARD — Minimax
Classic minimax over a 3×3 board (max depth 9). No alpha-beta pruning needed at this scale.
- X is maximising player, O is minimising player
- Terminal scores: X wins → +10, O wins → -10, draw → 0
- The session service always assigns X to the first player and O to the second. Both players run minimax, so both play optimally → every HARD game ends in a draw.

---

## 8. Testing Strategy

### 8.1 Unit Tests (no Spring context)

| Class | What it covers |
|-------|---------------|
| `WinDetectorTest` | All rows, columns, diagonals, draw, in-progress |
| `MoveValidatorTest` | Occupied cell, game already over |
| `BoardConverterTest` | `char[3][3]` ↔ `VARCHAR(9)` round-trips |
| `EasyMoveGeneratorTest` | Always returns a free cell |
| `MediumMoveGeneratorTest` | Takes win, blocks opponent win, random fallback |
| `MinimaxMoveGeneratorTest` | Never loses; both-optimal always draws |

### 8.2 Integration Tests — `@SpringBootTest` + Testcontainers

**Why Testcontainers over H2:** Flyway migrations use `BIGSERIAL` and PostgreSQL syntax that H2 does not fully replicate. Tests run against a real `postgres:16-alpine` container.

**`GameEngineControllerIT`:** Tests all REST endpoints against a live Spring context + PostgreSQL container.

**`GameSessionControllerIT`:** Uses Testcontainers for PostgreSQL and WireMock for the game engine. Verifies session creation, simulate 202, session detail with moves, 404/409 error cases.

### 8.3 SSE Integration Test

Uses `WebTestClient` with `text/event-stream` media type. Subscribes before triggering simulate. Collects events until `game-over`, asserts move count is between 5 and 9, asserts final event type is `game-over`. Uses `moveDelayMs=0` to avoid test slowdown.

### 8.4 Full Game Flow IT

`game-session-service` in `@SpringBootTest(webEnvironment=RANDOM_PORT)` with WireMock stubbing a realistic full game sequence for the engine (5-move X-wins scenario and a 9-move DRAW scenario). With `moveDelayMs=0`:

1. Create session → subscribe to SSE stream → trigger simulate → await `game-over` (max 10s)
2. GET `/sessions/{id}` → assert `status=FINISHED`, `moves` list matches stubbed sequence
3. Assert each SSE `move` event has correct `player`, `board`, `status`
4. Assert final SSE event type is `game-over` with expected `winner`/`DRAW`

For the HARD/DRAW scenario, stub the engine to return alternating moves consistent with a draw — this tests the full SSE sequence without needing a live engine instance.

---

## 9. Error Handling Summary

| Scenario | HTTP Status | Response body |
|----------|-------------|---------------|
| Game not found | 404 | `{timestamp, status, message}` |
| Invalid move (occupied/OOB) | 400 | same |
| Move on finished game | 409 | same |
| Session not found | 404 | same |
| Simulate on running session | 409 | same |
| Game engine unreachable (during sim) | SSE `error` event | `{message}` |
| SSE client disconnects | — | emitter removed silently |

---

## 10. Open Questions / Non-Goals

- **No authentication** — out of scope for this assignment
- **No pagination** on move history — max 9 moves per game, no need
- **No concurrent game protection** — one simulation per session, enforced by `SessionStatus.RUNNING` check
- **No persistent SSE reconnect** — if browser disconnects and reconnects after game ends, the emitter is gone; client falls back to `GET /sessions/{id}` for final state
