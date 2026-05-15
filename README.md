# Flamingo — Distributed Tic Tac Toe

Three Spring Boot microservices play Tic Tac Toe automatically with configurable AI strategies.  
Real-time move updates stream to the browser via SSE (Server-Sent Events).

## Services

| Service | Port | Responsibility |
|---------|------|----------------|
| `ui-service` | 8080 | Static HTML/CSS/JS — no backend logic |
| `game-session-service` | 8082 | AI strategies, async simulation, SSE broadcast |
| `game-engine-service` | 8081 | Pure game logic, board state, win detection |
| PostgreSQL | 5432 | Persistent state (two separate databases) |

## Prerequisites

- Java 17+
- Maven 3.9+
- Docker + Docker Compose v2

---

## Run Mode 1 — Dev (Postgres in Docker, services on localhost)

Start Postgres only:

```bash
docker compose up postgres -d
```

Then start each service in a separate terminal:

```bash
mvn spring-boot:run -pl game-engine-service
```

```bash
mvn spring-boot:run -pl game-session-service
```

```bash
mvn spring-boot:run -pl ui-service
```

Open [http://localhost:8080](http://localhost:8080).

---

## Run Mode 2 — Full Docker (one command)

```bash
docker compose --profile full up --build
```

Open [http://localhost:8080](http://localhost:8080).

To stop and remove containers:

```bash
docker compose --profile full down
```

---

## Build (without running)

```bash
mvn clean package -DskipTests
```

Produces a fat JAR in each module's `target/` directory.

---

## Running Tests

Unit tests (no Docker required):

```bash
mvn test -pl game-engine-service
mvn test -pl game-session-service
```

Integration tests (requires Docker for Testcontainers):

```bash
mvn verify -pl game-engine-service
mvn verify -pl game-session-service
```

---

## Configuration

| Property | Default | Description |
|----------|---------|-------------|
| `server.port` | 8081 / 8082 / 8080 | HTTP port per service |
| `game.engine.url` | `http://localhost:8081` | Session service → Engine URL |
| `simulation.executor.core-pool-size` | 5 | Async thread pool size |

Override via environment variables (Docker Compose sets these automatically in full mode):
```
SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/game_engine_db
GAME_ENGINE_URL=http://game-engine-service:8081
```
