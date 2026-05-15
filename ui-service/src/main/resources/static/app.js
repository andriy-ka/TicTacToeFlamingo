// ── Three.js animated dotted surface (background) ──────────────
// Adapted from a React + Three.js component to vanilla JS so it
// plugs into our static HTML/CSS UI without any framework.
(function initDottedSurface() {
    function boot() {
        const container = document.getElementById('dotted-surface');
        if (!container || typeof THREE === 'undefined') return;

        const SEPARATION = 150;
        const AMOUNTX = 40;
        const AMOUNTY = 60;

        const scene = new THREE.Scene();
        scene.fog = new THREE.Fog(0x020617, 2000, 10000);

        const camera = new THREE.PerspectiveCamera(
            60, window.innerWidth / window.innerHeight, 1, 10000);
        camera.position.set(0, 355, 1220);

        const renderer = new THREE.WebGLRenderer({ alpha: true, antialias: true });
        renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2));
        renderer.setSize(window.innerWidth, window.innerHeight);
        renderer.setClearColor(0x000000, 0);
        container.appendChild(renderer.domElement);

        const geometry = new THREE.BufferGeometry();
        const positions = [];
        const colors = [];

        // slate-400 = rgb(148, 163, 184) — subtle, harmonizes with the dark slate UI
        const R = 148 / 255, G = 163 / 255, B = 184 / 255;

        for (let ix = 0; ix < AMOUNTX; ix++) {
            for (let iy = 0; iy < AMOUNTY; iy++) {
                const x = ix * SEPARATION - (AMOUNTX * SEPARATION) / 2;
                const z = iy * SEPARATION - (AMOUNTY * SEPARATION) / 2;
                positions.push(x, 0, z);
                colors.push(R, G, B);
            }
        }

        geometry.setAttribute('position', new THREE.Float32BufferAttribute(positions, 3));
        geometry.setAttribute('color',    new THREE.Float32BufferAttribute(colors, 3));

        const material = new THREE.PointsMaterial({
            size: 7,
            vertexColors: true,
            transparent: true,
            opacity: 0.55,
            sizeAttenuation: true,
        });

        const points = new THREE.Points(geometry, material);
        scene.add(points);

        const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
        let count = 0;
        let animationId;

        function animate() {
            animationId = requestAnimationFrame(animate);
            if (!reducedMotion) {
                const arr = geometry.attributes.position.array;
                let i = 0;
                for (let ix = 0; ix < AMOUNTX; ix++) {
                    for (let iy = 0; iy < AMOUNTY; iy++) {
                        arr[i * 3 + 1] =
                            Math.sin((ix + count) * 0.3) * 50 +
                            Math.sin((iy + count) * 0.5) * 50;
                        i++;
                    }
                }
                geometry.attributes.position.needsUpdate = true;
                count += 0.1;
            }
            renderer.render(scene, camera);
        }

        function onResize() {
            camera.aspect = window.innerWidth / window.innerHeight;
            camera.updateProjectionMatrix();
            renderer.setSize(window.innerWidth, window.innerHeight);
        }
        window.addEventListener('resize', onResize);

        animate();
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', boot);
    } else {
        boot();
    }
})();

const SESSION_SERVICE = 'http://localhost:8082';

let selectedDifficulty = 'EASY';
let currentEventSource = null;

const $ = id => document.getElementById(id);

// ── Difficulty buttons ──────────────────────────────────────────
document.querySelectorAll('.difficulty-btn').forEach(btn => {
    btn.addEventListener('click', () => {
        document.querySelectorAll('.difficulty-btn').forEach(b => {
            b.classList.remove('active');
            b.setAttribute('aria-checked', 'false');
        });
        btn.classList.add('active');
        btn.setAttribute('aria-checked', 'true');
        selectedDifficulty = btn.dataset.difficulty;
    });
});

// ── Delay slider live value + gradient fill ─────────────────────
const delaySlider = $('delay-slider');
const delayValue  = $('delay-value');
updateSliderFill();
delaySlider.addEventListener('input', () => {
    delayValue.textContent = delaySlider.value + 'ms';
    updateSliderFill();
});

function updateSliderFill() {
    const pct = ((delaySlider.value - delaySlider.min) / (delaySlider.max - delaySlider.min)) * 100;
    delaySlider.style.setProperty('--slider-fill', pct + '%');
}

// ── Scoreboard (persisted in localStorage) ──────────────────────
const SCORE_KEY = 'flamingo.scores.v1';
const scores = loadScores();
renderScores();

function loadScores() {
    try {
        const raw = localStorage.getItem(SCORE_KEY);
        if (!raw) return { x: 0, o: 0, d: 0 };
        const parsed = JSON.parse(raw);
        return { x: +parsed.x || 0, o: +parsed.o || 0, d: +parsed.d || 0 };
    } catch { return { x: 0, o: 0, d: 0 }; }
}

function saveScores() {
    try { localStorage.setItem(SCORE_KEY, JSON.stringify(scores)); } catch {}
}

function renderScores() {
    $('score-x').textContent = scores.x;
    $('score-o').textContent = scores.o;
    $('score-d').textContent = scores.d;
}

// ── Start button ────────────────────────────────────────────────
$('start-btn').addEventListener('click', startSimulation);

async function startSimulation() {
    resetUi();
    setStartState('loading');
    setStatus('Creating session…');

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
        setStartState('idle');
        return;
    }

    if (currentEventSource) currentEventSource.close();
    currentEventSource = new EventSource(
        `${SESSION_SERVICE}/sessions/${sessionId}/stream`
    );
    setStatus('Connecting…');

    currentEventSource.onopen = () => {
        setSseConnected(true);
        setStatus('Waiting for first move…');
    };

    currentEventSource.addEventListener('move', e => {
        const move = JSON.parse(e.data);
        renderBoard(move.board, { lastRow: move.row, lastCol: move.col });
        appendToLog(move);
        setStatus(`Move ${move.moveNumber}: ${move.player} → row ${move.row}, col ${move.col}`);
    });

    currentEventSource.addEventListener('game-over', e => {
        const result = JSON.parse(e.data);
        renderBoard(result.board);
        if (result.status === 'DRAW') {
            scores.d++;
            setStatus("It's a Draw", 'draw');
        } else {
            if (result.winner === 'X') scores.x++; else scores.o++;
            const line = findWinningLine(result.board, result.winner);
            highlightWinnerCells(line);
            drawWinLine(line);
            launchConfetti(result.winner);
            setStatus(`Player ${result.winner} wins!`, 'win');
        }
        saveScores();
        renderScores();
        closeStream();
        setStartState('idle');
    });

    // Server-sent "error" event (named)
    currentEventSource.addEventListener('error', e => {
        if (e && e.data) {
            try { showError(JSON.parse(e.data).message); } catch { showError('Stream error'); }
        }
        closeStream();
        setStartState('idle');
    });

    // Connection-level error
    currentEventSource.onerror = () => {
        if (!currentEventSource || currentEventSource.readyState === EventSource.CLOSED) return;
        showError('SSE connection lost');
        closeStream();
        setStartState('idle');
    };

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
        setStartState('idle');
    }
}

// ── Board rendering ─────────────────────────────────────────────
function renderBoard(board, opts = {}) {
    const { lastRow, lastCol } = opts;
    for (let r = 0; r < 3; r++) {
        for (let c = 0; c < 3; c++) {
            const cell = document.querySelector(`.cell[data-row="${r}"][data-col="${c}"]`);
            const symbol = (board[r][c] || ' ').trim();
            const prev = cell.dataset.symbol || '';
            cell.className = 'cell';
            if (symbol === 'X') cell.classList.add('x');
            else if (symbol === 'O') cell.classList.add('o');

            if (symbol && symbol !== prev) {
                cell.innerHTML = `<span class="cell-mark">${symbol}</span>`;
                cell.classList.add('placed');
            } else if (!symbol) {
                cell.innerHTML = '';
            }
            cell.dataset.symbol = symbol;

            if (lastRow === r && lastCol === c) cell.classList.add('last');
        }
    }
}

function highlightWinnerCells(line) {
    if (!line) return;
    line.forEach(([r, c]) => {
        document.querySelector(`.cell[data-row="${r}"][data-col="${c}"]`)
                ?.classList.add('winner');
    });
}

function findWinningLine(board, player) {
    if (!player) return null;
    const lines = [
        [[0,0],[0,1],[0,2]], [[1,0],[1,1],[1,2]], [[2,0],[2,1],[2,2]],
        [[0,0],[1,0],[2,0]], [[0,1],[1,1],[2,1]], [[0,2],[1,2],[2,2]],
        [[0,0],[1,1],[2,2]], [[0,2],[1,1],[2,0]]
    ];
    return lines.find(line =>
        line.every(([r, c]) => (board[r][c] || '').trim() === player)
    ) ?? null;
}

// ── Winning line overlay ────────────────────────────────────────
function drawWinLine(line) {
    const svg = $('win-line');
    const lineEl = svg.querySelector('line');
    if (!line) { svg.classList.remove('visible'); return; }

    // Map cell centers to viewBox 0..100 coordinates.
    // Cells are inside the board with 8px padding + 8px gap. Use approximate
    // center percentages: col 0 ≈ 18.5%, col 1 ≈ 50%, col 2 ≈ 81.5%.
    const centers = [18.5, 50, 81.5];
    const [a, b] = [line[0], line[2]];
    lineEl.setAttribute('x1', centers[a[1]]);
    lineEl.setAttribute('y1', centers[a[0]]);
    lineEl.setAttribute('x2', centers[b[1]]);
    lineEl.setAttribute('y2', centers[b[0]]);

    // Restart the keyframe animation.
    svg.classList.remove('visible');
    void svg.offsetWidth;
    svg.classList.add('visible');
}

// ── Confetti ────────────────────────────────────────────────────
function launchConfetti(winner) {
    if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) return;
    const host = $('confetti');
    host.innerHTML = '';
    const colors = winner === 'X'
        ? ['#38bdf8', '#60a5fa', '#fbbf24', '#a78bfa']
        : ['#f472b6', '#fb7185', '#fbbf24', '#a78bfa'];
    const count = 36;
    for (let i = 0; i < count; i++) {
        const p = document.createElement('span');
        p.className = 'confetti-piece';
        const angle = (Math.PI * 2 * i) / count + (Math.random() - 0.5) * 0.4;
        const dist = 140 + Math.random() * 120;
        p.style.background = colors[i % colors.length];
        p.style.setProperty('--dx', Math.cos(angle) * dist + 'px');
        p.style.setProperty('--dy', Math.sin(angle) * dist + 'px');
        p.style.setProperty('--rot', (Math.random() * 720 - 360) + 'deg');
        p.style.animationDelay = (Math.random() * 0.1) + 's';
        host.appendChild(p);
    }
    setTimeout(() => { host.innerHTML = ''; }, 1800);
}

// ── Move log ────────────────────────────────────────────────────
function appendToLog(move) {
    const log = $('move-log');
    const empty = log.querySelector('.log-empty');
    if (empty) empty.remove();

    const entry = document.createElement('div');
    entry.className = `log-entry ${move.player === 'X' ? 'x-move' : 'o-move'}`;
    entry.innerHTML = `
        <span class="log-num">#${move.moveNumber}</span>
        <span class="log-chip">${move.player}</span>
        <span class="log-coord">[${move.row}, ${move.col}]</span>
        <span class="log-status">${move.status}</span>
    `;
    log.appendChild(entry);
    log.scrollTop = log.scrollHeight;
}

// ── UI helpers ──────────────────────────────────────────────────
function resetUi() {
    document.querySelectorAll('.cell').forEach(c => {
        c.className = 'cell';
        c.innerHTML = '';
        delete c.dataset.symbol;
    });
    const log = $('move-log');
    log.innerHTML = '<div class="log-empty">Game in progress…</div>';
    $('win-line').classList.remove('visible');
    $('confetti').innerHTML = '';
    setSseConnected(false);
}

function setStatus(msg, type = '') {
    const badge = $('status-badge');
    badge.textContent = msg;
    badge.className = 'status-badge ' + type;
}

function showError(msg) { setStatus(msg, 'error'); }

function setSseConnected(connected) {
    $('sse-dot').className = connected ? 'sse-dot connected' : 'sse-dot';
    if ($('sse-dot').classList.contains('connected') && !$('sse-dot').querySelector('.sse-pulse')) {
        $('sse-dot').innerHTML = '<span class="sse-pulse"></span>';
    }
    $('sse-label').textContent = connected ? 'SSE connected' : 'Disconnected';
}

function setStartState(state) {
    const btn = $('start-btn');
    if (state === 'loading') {
        btn.disabled = true;
        btn.classList.add('loading');
    } else {
        btn.disabled = false;
        btn.classList.remove('loading');
    }
}

function closeStream() {
    if (currentEventSource) {
        currentEventSource.close();
        currentEventSource = null;
    }
    setSseConnected(false);
}
