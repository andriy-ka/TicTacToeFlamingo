# AGENTS.md

Conventions for AI agents (Claude Code, Copilot, etc.) working in this repo.
Human contributors should also follow these — they're not agent-specific, just
documented here for fast onboarding.

## Project at a glance

Distributed Tic-Tac-Toe over three Spring Boot 3.2.5 / Java 17 services
(multi-module Maven). Postgres for persistence, Flyway for migrations, SSE for
real-time move streaming, Testcontainers for integration tests.

| Module | Port | Role |
|--------|------|------|
| `game-engine-service` | 8081 | Pure game rules — board state, move validation, win detection |
| `game-session-service` | 8082 | AI strategies (Easy/Medium/Hard), async simulation, SSE broadcast |
| `ui-service` | 8080 | Static HTML/CSS/JS — no backend logic |

The session service is the only caller of the engine service (`GameEngineClient`).

## Build & run

```bash
mvn clean compile                         # whole reactor
mvn -pl <module> compile                  # single module
mvn -pl <module> test                     # unit tests
mvn -pl <module> verify                   # unit + IT (needs Docker for Testcontainers)
mvn clean package -DskipTests             # fat JARs in each target/

docker compose up postgres -d             # Postgres only (Run Mode 1)
docker compose --profile full up --build  # everything in Docker (Run Mode 2)
```

See `README.md` for the full run-mode walkthrough.

## Code conventions

These were enforced in a repo-wide refactor — please keep them consistent in
new code and propagate to anything you touch.

### Constants for string literals

Pull string literals into `private static final String` constants, **even if
the literal appears only once**. Especially:

- HTTP endpoint paths (`/games`, `/{gameId}`, `/{sessionId}/simulate`, …)
- Spring property keys passed to `@Value("${...}")`
- Spring bean names (`@Async(...)`, `@Bean(...)`)
- SSE event names (`move`, `game-over`, `error`)
- Error message prefixes
- Repeated header/MIME values in tests

Compile-time-constant `static final String`s work inside annotations like
`@RequestMapping`, `@PostMapping`, `@Value`, `@Async`, `@CrossOrigin` — so
there's no annotation reason to keep literals inline.

Example (`GameController`):

```java
public static final String GAMES_BASE_PATH = "/games";
public static final String GAME_ID_PATH   = "/{gameId}";
public static final String MOVE_PATH      = GAME_ID_PATH + "/move";

@RequestMapping(GAMES_BASE_PATH)
…
@PostMapping(MOVE_PATH)
…
@GetMapping(GAME_ID_PATH)
```

Constants used outside their declaring class (e.g. paths consumed by tests or
SpEL bean names) should be `public static final`. Internal ones stay `private`.

### No magic numbers in loops

Avoid `for (int i = 0; i < 3; i++)` style loops where the number means
something. Extract a named constant and rename the counter to match its role:

```java
private static final int BOARD_SIZE = 3;
…
for (int row = 0; row < BOARD_SIZE; row++) {
    for (int col = 0; col < BOARD_SIZE; col++) {
        …
    }
}
```

Same for "9" (board cell count), "2" (max index), score values in the minimax,
etc. Existing constants to reuse:

- `BOARD_SIZE = 3`, `BOARD_CELL_COUNT = 9`
- `EMPTY_CELL = ' '`, `PLAYER_X = 'X'`, `PLAYER_O = 'O'`
- `X_WIN_SCORE`, `O_WIN_SCORE`, `DRAW_SCORE` in `HardMoveGenerator`

`EasyMoveGenerator.BOARD_SIZE` / `.EMPTY_CELL` are package-private and reused
by `MediumMoveGenerator` and `HardMoveGenerator` to avoid drift.

### Loop variable naming

Single-letter `i`/`r`/`c`/`b` only when index has no meaning. Otherwise prefer
`row`, `col`, `line`, `cellIndex`, `gameIndex`, `branchScore`, etc.

### Comments

Default to none. Write a comment only when the *why* is non-obvious (hidden
invariant, workaround, surprising constraint). Don't narrate what the code
does — names should already do that. Don't reference tickets, PRs, or callers.

## Secrets & environment

**Never commit credentials.** All DB credentials and tunable URLs/pool sizes
flow through environment variables.

- `.env` is gitignored; `.env.example` documents the required keys.
- `docker-compose.yml` uses `${POSTGRES_USER}` / `${POSTGRES_PASSWORD}` with
  no fallback — missing env vars cause Postgres to fail to start (intentional).
- `application.properties` reads `${SPRING_DATASOURCE_USERNAME:}` etc. with
  empty defaults. Non-secret defaults (URLs, pool sizes) are kept inline.

To run locally:

```bash
cp .env.example .env
# fill in values, then:
docker compose up postgres -d
```

Integration tests use Testcontainers with `@ServiceConnection`, so they
override the datasource properties and don't need a real `.env`.

## Testing

- **Unit tests**: pure JUnit + AssertJ, no Spring context. Examples:
  `BoardConverterTest`, `WinDetectorTest`, `MoveValidatorTest`,
  `EasyMoveGeneratorTest`, `MediumMoveGeneratorTest`, `HardMoveGeneratorTest`.
- **Integration tests** (`*IT.java`): `@SpringBootTest` +
  `PostgreSQLContainer` via `@ServiceConnection`. Session-service ITs stub the
  engine service with WireMock.
- `SseStreamIT` drives a full simulated game through WireMock scenario states
  and asserts SSE event ordering — touch carefully.

Run a single test class:

```bash
mvn -pl game-session-service test -Dtest=HardMoveGeneratorTest
```

## Where things live

- Game rules: `game-engine-service/.../service/{BoardConverter,MoveValidator,WinDetector}.java`
- AI strategies: `game-session-service/.../ai/*MoveGenerator.java`
- HTTP wiring: `*/controller/*Controller.java`
- Engine ↔ Session contract: `game-session-service/.../dto/engine/*` (mirrors engine DTOs)
- Async config: `game-session-service/.../config/AsyncConfig.java`
- Flyway migrations: `*/src/main/resources/db/migration/V*__*.sql`
- Design notes / plans: `docs/superpowers/{specs,plans}/`

## When making changes

1. Run `mvn clean compile test-compile` before declaring a refactor done —
   incremental compilation skips files that look unchanged.
2. UI changes can't be verified by the build; start the dev server and click
   through, or say explicitly that the UI wasn't exercised.
3. Don't add backwards-compatibility shims, dead aliases, or "removed" comment
   stubs. Delete cleanly.
4. Don't introduce new abstractions for hypothetical future needs.
