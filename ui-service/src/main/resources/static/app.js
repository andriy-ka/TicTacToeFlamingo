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
