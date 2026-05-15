# Part 4: UI Service + Dockerfiles + README — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Implement the static UI (index.html, style.css, app.js), multi-stage Dockerfiles for all three services, and a README with both run modes.

**Architecture:** The UI service only serves static files — no Spring MVC controllers. The browser talks directly to `http://localhost:8082` (game-session-service) for all API calls and SSE. This works in dev mode (both services on localhost) and in Docker mode (port 8082 is published). Dockerfiles use a two-stage build: Maven build stage (repo root as context so the parent POM is reachable), then a minimal JRE runtime stage.

**Tech Stack:** Vanilla JS (EventSource API, fetch), CSS Grid, Spring Boot static resource serving, Docker multi-stage builds (maven:3.9-eclipse-temurin-17-alpine → eclipse-temurin:17-jre-alpine)

**Prerequisite:** Parts 1–3 complete.

---

## File Map

```
ui-service/src/main/resources/static/
├── index.html
├── style.css
└── app.js

game-engine-service/
└── Dockerfile

game-session-service/
└── Dockerfile

ui-service/
└── Dockerfile

README.md
```

---

## Task 1: `index.html` — page structure

**Files:**
- Create: `ui-service/src/main/resources/static/index.html`

- [ ] **Step 1: Create `index.html`**

```html
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Tic Tac Toe — Distributed</title>
    <link rel="stylesheet" href="style.css">
</head>
<body>
<div class="container">
    <h1>Tic Tac Toe <span class="subtitle">Distributed</span></h1>

    <div class="layout">

        <!-- Left panel: controls -->
        <div class="panel controls-panel">
            <div class="section">
                <div class="section-label">Difficulty</div>
                <div class="difficulty-group">
                    <button class="difficulty-btn active" data-difficulty="EASY">Easy</button>
                    <button class="difficulty-btn" data-difficulty="MEDIUM">Medium</button>
                    <button class="difficulty-btn" data-difficulty="HARD">Hard</button>
                </div>
            </div>

            <div class="section">
                <div class="section-label">Move Delay: <span id="delay-value">500ms</span></div>
                <input type="range" id="delay-slider" min="100" max="3000" value="500" step="100">
            </div>

            <button id="start-btn" class="start-btn">&#9654; Start Simulation</button>

            <div class="section status-section">
                <div class="sse-indicator">
                    <span id="sse-dot" class="sse-dot"></span>
                    <span id="sse-label">SSE disconnected</span>
                </div>
                <div id="status-badge" class="status-badge">Ready</div>
            </div>
        </div>

        <!-- Right panel: board + log -->
        <div class="panel game-panel">
            <div class="board">
                <div class="cell" data-row="0" data-col="0"></div>
                <div class="cell" data-row="0" data-col="1"></div>
                <div class="cell" data-row="0" data-col="2"></div>
                <div class="cell" data-row="1" data-col="0"></div>
                <div class="cell" data-row="1" data-col="1"></div>
                <div class="cell" data-row="1" data-col="2"></div>
                <div class="cell" data-row="2" data-col="0"></div>
                <div class="cell" data-row="2" data-col="1"></div>
                <div class="cell" data-row="2" data-col="2"></div>
            </div>

            <div class="log-section">
                <div class="log-title">Move History</div>
                <div id="move-log" class="move-log"></div>
            </div>
        </div>

    </div>
</div>
<script src="app.js"></script>
</body>
</html>
```

- [ ] **Step 2: Verify the file is in the correct static resources directory**

Open `http://localhost:8080` (ui-service must be running). Expected: the page loads with two panels. No JS errors in browser console yet.

---

## Task 2: `style.css` — dark theme

**Files:**
- Create: `ui-service/src/main/resources/static/style.css`

- [ ] **Step 1: Create `style.css`**

```css
*, *::before, *::after { box-sizing: border-box; margin: 0; padding: 0; }

body {
    background: #020617;
    color: #e2e8f0;
    font-family: 'Segoe UI', system-ui, sans-serif;
    min-height: 100vh;
    display: flex;
    align-items: flex-start;
    justify-content: center;
    padding: 32px 16px;
}

.container { width: 100%; max-width: 860px; }

h1 {
    font-size: 1.8rem;
    font-weight: 700;
    margin-bottom: 24px;
    color: #f1f5f9;
}

h1 .subtitle {
    font-size: 1rem;
    font-weight: 400;
    color: #64748b;
    margin-left: 8px;
}

/* ── Two-column layout ── */
.layout {
    display: grid;
    grid-template-columns: 260px 1fr;
    gap: 20px;
}

@media (max-width: 640px) {
    .layout { grid-template-columns: 1fr; }
}

.panel {
    background: #0f172a;
    border: 1px solid #1e293b;
    border-radius: 12px;
    padding: 20px;
}

/* ── Controls ── */
.section { margin-bottom: 20px; }

.section-label {
    font-size: 0.78rem;
    font-weight: 600;
    color: #94a3b8;
    text-transform: uppercase;
    letter-spacing: 0.06em;
    margin-bottom: 8px;
}

.difficulty-group {
    display: flex;
    gap: 6px;
}

.difficulty-btn {
    flex: 1;
    padding: 7px 0;
    border: 1px solid #334155;
    border-radius: 6px;
    background: #1e293b;
    color: #94a3b8;
    font-size: 0.82rem;
    cursor: pointer;
    transition: all 0.15s;
}

.difficulty-btn:hover { border-color: #475569; color: #e2e8f0; }

.difficulty-btn.active {
    background: #1d4ed8;
    border-color: #3b82f6;
    color: #fff;
    font-weight: 600;
}

input[type="range"] {
    width: 100%;
    accent-color: #3b82f6;
    margin-top: 6px;
}

.start-btn {
    width: 100%;
    padding: 11px;
    background: #16a34a;
    border: none;
    border-radius: 8px;
    color: #fff;
    font-size: 0.95rem;
    font-weight: 600;
    cursor: pointer;
    transition: background 0.15s;
    margin-bottom: 20px;
}

.start-btn:hover { background: #15803d; }
.start-btn:disabled { background: #1e293b; color: #475569; cursor: not-allowed; }

/* ── SSE indicator ── */
.sse-indicator {
    display: flex;
    align-items: center;
    gap: 8px;
    font-size: 0.78rem;
    color: #64748b;
    margin-bottom: 10px;
}

.sse-dot {
    width: 8px;
    height: 8px;
    border-radius: 50%;
    background: #475569;
    flex-shrink: 0;
}

.sse-dot.connected {
    background: #4ade80;
    box-shadow: 0 0 6px #4ade80;
    animation: pulse 1.5s infinite;
}

@keyframes pulse {
    0%, 100% { opacity: 1; }
    50%       { opacity: 0.4; }
}

/* ── Status badge ── */
.status-badge {
    font-size: 0.82rem;
    color: #94a3b8;
    min-height: 20px;
    word-break: break-word;
}

.status-badge.win  { color: #4ade80; font-weight: 700; font-size: 1rem; }
.status-badge.draw { color: #f59e0b; font-weight: 700; font-size: 1rem; }
.status-badge.error { color: #f87171; }

/* ── Board ── */
.game-panel { display: flex; flex-direction: column; gap: 20px; }

.board {
    display: grid;
    grid-template-columns: repeat(3, 1fr);
    gap: 6px;
    aspect-ratio: 1 / 1;
    max-width: 360px;
    margin: 0 auto;
}

.cell {
    background: #1e293b;
    border: 1px solid #334155;
    border-radius: 8px;
    display: flex;
    align-items: center;
    justify-content: center;
    font-size: 2.4rem;
    font-weight: 800;
    color: #475569;
    transition: background 0.2s, color 0.2s;
    cursor: default;
    user-select: none;
}

.cell.x { color: #38bdf8; }
.cell.o { color: #f472b6; }
.cell.winner {
    background: #14532d;
    border-color: #4ade80;
    color: #4ade80;
}

/* ── Move log ── */
.log-section { flex: 1; display: flex; flex-direction: column; }

.log-title {
    font-size: 0.78rem;
    font-weight: 600;
    color: #64748b;
    text-transform: uppercase;
    letter-spacing: 0.06em;
    margin-bottom: 8px;
}

.move-log {
    background: #020617;
    border: 1px solid #1e293b;
    border-radius: 8px;
    padding: 10px;
    min-height: 120px;
    max-height: 280px;
    overflow-y: auto;
    font-family: monospace;
    font-size: 0.8rem;
    line-height: 1.8;
}

.log-entry { color: #64748b; }
.log-entry.x-move { color: #38bdf8; }
.log-entry.o-move { color: #f472b6; }
```

- [ ] **Step 2: Verify styles load**

Reload `http://localhost:8080`. Expected: dark background, two-panel layout, styled difficulty buttons, board grid visible.

---

## Task 3: `app.js` — game logic and SSE

**Files:**
- Create: `ui-service/src/main/resources/static/app.js`

- [ ] **Step 1: Create `app.js`**

```javascript
const SESSION_SERVICE = 'http://localhost:8082';

let selectedDifficulty = 'EASY';
let currentEventSource = null;

// ── Difficulty buttons ──────────────────────────────────────────
document.querySelectorAll('.difficulty-btn').forEach(btn => {
    btn.addEventListener('click', () => {
        document.querySelectorAll('.difficulty-btn').forEach(b => b.classList.remove('active'));
        btn.classList.add('active');
        selectedDifficulty = btn.dataset.difficulty;
    });
});

// ── Delay slider live value ─────────────────────────────────────
const delaySlider = document.getElementById('delay-slider');
const delayValue  = document.getElementById('delay-value');
delaySlider.addEventListener('input', () => {
    delayValue.textContent = delaySlider.value + 'ms';
});

// ── Start button ────────────────────────────────────────────────
document.getElementById('start-btn').addEventListener('click', startSimulation);

async function startSimulation() {
    resetUi();
    setStartEnabled(false);
    setStatus('Creating session…');

    // 1. Create session
    let sessionId;
    try {
        const resp = await fetch(`${SESSION_SERVICE}/sessions`, {
            method:  'POST',
            headers: { 'Content-Type': 'application/json' },
            body:    JSON.stringify({
                difficulty:  selectedDifficulty,
                moveDelayMs: parseInt(delaySlider.value)
            })
        });
        if (!resp.ok) {
            const body = await resp.json().catch(() => ({}));
            throw new Error(body.message || `HTTP ${resp.status}`);
        }
        const data = await resp.json();
        sessionId = data.sessionId;
    } catch (err) {
        showError('Session create failed: ' + err.message);
        setStartEnabled(true);
        return;
    }

    // 2. Open SSE stream — must happen BEFORE triggering simulation
    if (currentEventSource) currentEventSource.close();
    currentEventSource = new EventSource(
        `${SESSION_SERVICE}/sessions/${sessionId}/stream`
    );
    setStatus('Connected — waiting for moves…');

    currentEventSource.onopen = () => setSseConnected(true);

    currentEventSource.addEventListener('move', e => {
        const move = JSON.parse(e.data);
        renderBoard(move.board);
        appendToLog(move);
        setStatus(`Move ${move.moveNumber}: ${move.player} → [${move.row}, ${move.col}]`);
    });

    currentEventSource.addEventListener('game-over', e => {
        const result = JSON.parse(e.data);
        renderBoard(result.board);
        highlightWinnerCells(result.board, result.winner);
        if (result.status === 'DRAW') {
            setStatus("It's a Draw!", 'draw');
        } else {
            setStatus(`Player ${result.winner} Wins!`, 'win');
        }
        closeStream();
        setStartEnabled(true);
    });

    // Named SSE "error" event sent by SimulationService on engine failure
    currentEventSource.addEventListener('error', e => {
        if (e.data) {
            showError(JSON.parse(e.data).message);
        }
        closeStream();
        setStartEnabled(true);
    });

    // Connection-level error (server down, network failure)
    currentEventSource.onerror = () => {
        if (currentEventSource.readyState === EventSource.CLOSED) return;
        showError('SSE connection lost');
        closeStream();
        setStartEnabled(true);
    };

    // 3. Trigger simulation (202 Accepted — async on server)
    try {
        const resp = await fetch(
            `${SESSION_SERVICE}/sessions/${sessionId}/simulate`,
            { method: 'POST' }
        );
        if (!resp.ok && resp.status !== 202) {
            const body = await resp.json().catch(() => ({}));
            throw new Error(body.message || `HTTP ${resp.status}`);
        }
    } catch (err) {
        showError('Simulate failed: ' + err.message);
        closeStream();
        setStartEnabled(true);
    }
}

// ── Board rendering ─────────────────────────────────────────────
function renderBoard(board) {
    for (let r = 0; r < 3; r++) {
        for (let c = 0; c < 3; c++) {
            const cell = document.querySelector(`.cell[data-row="${r}"][data-col="${c}"]`);
            const symbol = board[r][c].trim();
            cell.textContent = symbol;
            cell.className   = 'cell';
            if (symbol === 'X') cell.classList.add('x');
            if (symbol === 'O') cell.classList.add('o');
        }
    }
}

function highlightWinnerCells(board, winner) {
    if (!winner) return;
    const line = findWinningLine(board, winner);
    if (!line) return;
    line.forEach(([r, c]) => {
        document.querySelector(`.cell[data-row="${r}"][data-col="${c}"]`)
                .classList.add('winner');
    });
}

function findWinningLine(board, player) {
    const lines = [
        [[0,0],[0,1],[0,2]], [[1,0],[1,1],[1,2]], [[2,0],[2,1],[2,2]],
        [[0,0],[1,0],[2,0]], [[0,1],[1,1],[2,1]], [[0,2],[1,2],[2,2]],
        [[0,0],[1,1],[2,2]], [[0,2],[1,1],[2,0]]
    ];
    return lines.find(line => line.every(([r, c]) => board[r][c] === player)) ?? null;
}

// ── Move log ────────────────────────────────────────────────────
function appendToLog(move) {
    const log   = document.getElementById('move-log');
    const entry = document.createElement('div');
    entry.className = `log-entry ${move.player === 'X' ? 'x-move' : 'o-move'}`;
    entry.textContent = `#${move.moveNumber}  ${move.player}  →  [${move.row}, ${move.col}]  ${move.status}`;
    log.appendChild(entry);
    log.scrollTop = log.scrollHeight;
}

// ── UI helpers ──────────────────────────────────────────────────
function resetUi() {
    document.querySelectorAll('.cell').forEach(c => { c.textContent = ''; c.className = 'cell'; });
    document.getElementById('move-log').innerHTML = '';
    setSseConnected(false);
}

function setStatus(msg, type = '') {
    const badge = document.getElementById('status-badge');
    badge.textContent = msg;
    badge.className   = 'status-badge ' + type;
}

function showError(msg) { setStatus(msg, 'error'); }

function setSseConnected(connected) {
    document.getElementById('sse-dot').className   = connected ? 'sse-dot connected' : 'sse-dot';
    document.getElementById('sse-label').textContent = connected ? 'SSE connected' : 'SSE disconnected';
}

function setStartEnabled(enabled) {
    document.getElementById('start-btn').disabled = !enabled;
}

function closeStream() {
    if (currentEventSource) {
        currentEventSource.close();
        currentEventSource = null;
    }
    setSseConnected(false);
}
```

- [ ] **Step 2: Run `mvn spring-boot:run -pl ui-service` and open `http://localhost:8080`**

Expected: page loads, all three difficulty buttons visible, slider shows "500ms", "Start Simulation" button is active.

- [ ] **Step 3: With game-engine-service and game-session-service also running, click Start Simulation**

Expected:
- Status badge changes to "Creating session…", then "Connected — waiting for moves…"
- SSE dot turns green and pulses
- Board cells fill in one by one at the configured delay
- Move log appends entries in blue (X) and pink (O)
- After the game ends: winning cells turn green, status shows "Player X/O Wins!" or "It's a Draw!"
- SSE dot goes grey, Start button re-enables

- [ ] **Step 4: Change difficulty to HARD, click Start Simulation again**

Expected: a new game starts; with HARD difficulty both AIs play minimax, result is always DRAW.

- [ ] **Step 5: Commit**

```bash
git add ui-service/src/main/resources/static/
git commit -m "feat: implement UI service — board, SSE stream, difficulty controls"
```

---

## Task 4: `game-engine-service/Dockerfile`

**Files:**
- Create: `game-engine-service/Dockerfile`

- [ ] **Step 1: Create `game-engine-service/Dockerfile`**

```dockerfile
# ── Stage 1: build ────────────────────────────────────────────────────────────
FROM maven:3.9-eclipse-temurin-17-alpine AS build
WORKDIR /app

# Copy all pom.xml files first so Maven can resolve the multi-module reactor.
# This layer is cached as long as no pom.xml changes — speeds up subsequent builds.
COPY pom.xml                          ./
COPY game-engine-service/pom.xml      ./game-engine-service/
COPY game-session-service/pom.xml     ./game-session-service/
COPY ui-service/pom.xml               ./ui-service/

# Download dependencies for this module and its parents (-am = also-make)
RUN mvn dependency:go-offline -pl game-engine-service -am -q

# Copy source and build (skip tests — run separately in CI)
COPY game-engine-service/src ./game-engine-service/src
RUN mvn package -pl game-engine-service -am -DskipTests -q

# ── Stage 2: runtime ──────────────────────────────────────────────────────────
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/game-engine-service/target/*.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
```

- [ ] **Step 2: Verify the Dockerfile builds (from repo root)**

```bash
docker build -f game-engine-service/Dockerfile -t flamingo-engine .
```

Expected: build succeeds, image tagged `flamingo-engine` is created. No errors.

- [ ] **Step 3: Commit**

```bash
git add game-engine-service/Dockerfile
git commit -m "feat: add multi-stage Dockerfile for game-engine-service"
```

---

## Task 5: `game-session-service/Dockerfile`

**Files:**
- Create: `game-session-service/Dockerfile`

- [ ] **Step 1: Create `game-session-service/Dockerfile`**

```dockerfile
# ── Stage 1: build ────────────────────────────────────────────────────────────
FROM maven:3.9-eclipse-temurin-17-alpine AS build
WORKDIR /app

COPY pom.xml                          ./
COPY game-engine-service/pom.xml      ./game-engine-service/
COPY game-session-service/pom.xml     ./game-session-service/
COPY ui-service/pom.xml               ./ui-service/

RUN mvn dependency:go-offline -pl game-session-service -am -q

COPY game-session-service/src ./game-session-service/src
RUN mvn package -pl game-session-service -am -DskipTests -q

# ── Stage 2: runtime ──────────────────────────────────────────────────────────
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/game-session-service/target/*.jar app.jar
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "app.jar"]
```

- [ ] **Step 2: Verify the Dockerfile builds (from repo root)**

```bash
docker build -f game-session-service/Dockerfile -t flamingo-session .
```

Expected: build succeeds, image `flamingo-session` created.

- [ ] **Step 3: Commit**

```bash
git add game-session-service/Dockerfile
git commit -m "feat: add multi-stage Dockerfile for game-session-service"
```

---

## Task 6: `ui-service/Dockerfile`

**Files:**
- Create: `ui-service/Dockerfile`

- [ ] **Step 1: Create `ui-service/Dockerfile`**

```dockerfile
# ── Stage 1: build ────────────────────────────────────────────────────────────
FROM maven:3.9-eclipse-temurin-17-alpine AS build
WORKDIR /app

COPY pom.xml                          ./
COPY game-engine-service/pom.xml      ./game-engine-service/
COPY game-session-service/pom.xml     ./game-session-service/
COPY ui-service/pom.xml               ./ui-service/

RUN mvn dependency:go-offline -pl ui-service -am -q

COPY ui-service/src ./ui-service/src
RUN mvn package -pl ui-service -am -DskipTests -q

# ── Stage 2: runtime ──────────────────────────────────────────────────────────
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/ui-service/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
```

- [ ] **Step 2: Verify the Dockerfile builds (from repo root)**

```bash
docker build -f ui-service/Dockerfile -t flamingo-ui .
```

Expected: build succeeds, image `flamingo-ui` created.

- [ ] **Step 3: Commit**

```bash
git add ui-service/Dockerfile
git commit -m "feat: add multi-stage Dockerfile for ui-service"
```

---

## Task 7: `README.md`

**Files:**
- Create: `README.md`

- [ ] **Step 1: Create `README.md`**

````markdown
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
````

- [ ] **Step 2: Commit**

```bash
git add README.md
git commit -m "docs: add README with both run modes and build instructions"
```

---

## Task 8: Smoke-test dev mode

- [ ] **Step 1: Start Postgres**

```bash
docker compose up postgres -d
```

Expected: `flamingo-postgres-1` container is healthy.

```bash
docker compose ps
```

Expected output includes `postgres` with status `healthy`.

- [ ] **Step 2: Start all three services**

In three separate terminals:

```bash
mvn spring-boot:run -pl game-engine-service
```
Expected: `Started GameEngineApplication on port 8081`

```bash
mvn spring-boot:run -pl game-session-service
```
Expected: `Started GameSessionApplication on port 8082`

```bash
mvn spring-boot:run -pl ui-service
```
Expected: `Started UiApplication on port 8080`

- [ ] **Step 3: Verify the engine is up**

```bash
curl -s -X POST http://localhost:8081/games | python -m json.tool
```

Expected: JSON with `gameId`, empty board (`[" "," "," "]` rows), `status: IN_PROGRESS`.

- [ ] **Step 4: Open the UI and run a simulation**

Open `http://localhost:8080` in a browser.

1. Select **Medium** difficulty, set delay to **500ms**
2. Click **Start Simulation**
3. Watch moves appear on the board with the pulsing green SSE dot
4. Verify the move log shows entries coloured blue (X) and pink (O)
5. Verify the game ends with a winner highlight or "It's a Draw!"

- [ ] **Step 5: Change to HARD and run again**

Expected: status always shows "It's a Draw!" (minimax both sides never loses).

---

## Task 9: Smoke-test full Docker mode

- [ ] **Step 1: Stop any locally running services and Postgres**

Stop the three `mvn spring-boot:run` processes (Ctrl+C each).

```bash
docker compose down
```

- [ ] **Step 2: Build and start everything**

```bash
docker compose --profile full up --build
```

Expected: Maven builds all three JARs, four containers start (`postgres`, `game-engine-service`, `game-session-service`, `ui-service`). Postgres healthcheck passes, Spring services start in order. Watch for `Started GameEngineApplication`, `Started GameSessionApplication`, `Started UiApplication` in the log output.

- [ ] **Step 3: Open the UI**

Open `http://localhost:8080`. Run a simulation exactly as in Task 8 Steps 4–5.

Expected: identical behaviour to dev mode.

- [ ] **Step 4: Verify data persists across a restart**

```bash
docker compose --profile full restart game-session-service
```

Expected: service restarts cleanly; Flyway runs migrations against the existing schema, logs `Successfully applied 0 migration(s)` (schema already up to date).

- [ ] **Step 5: Tear down**

```bash
docker compose --profile full down
```

Expected: all containers removed. Postgres volume `postgres_data` is retained (data survives across `up`/`down` cycles; use `down -v` to also remove the volume).

- [ ] **Step 6: Final commit**

```bash
git add .
git commit -m "chore: all four implementation parts complete — distributed tic tac toe"
```

---

## Self-review

**Spec coverage:**
- ✅ index.html two-column layout (controls + board + log)
- ✅ Difficulty buttons toggle (EASY / MEDIUM / HARD), configurable in real time
- ✅ Move delay slider 100–3000ms with live value display
- ✅ Start button disables during simulation, re-enables on game-over
- ✅ SSE connection indicator (pulsing green dot)
- ✅ Board rendering with X=blue, O=pink, winner=green
- ✅ Move history log scrollable
- ✅ app.js: create session → open EventSource → trigger simulate → handle SSE events
- ✅ Dockerfiles: multi-stage (maven build → jre runtime), repo root build context, `-am` flag
- ✅ Both run modes documented in README
- ✅ Testcontainers integration test instructions in README

**Placeholder scan:** None found.

**Type consistency:** `data.sessionId` in app.js matches `SessionResponse` record field `sessionId`. `move.row` / `move.col` match `SseMoveEvent` fields. `result.winner` / `result.status` match `SseGameOverEvent` fields.
````
