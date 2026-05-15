package com.flamingo.session.service;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import com.flamingo.session.ai.MoveGenerator;
import com.flamingo.session.ai.MoveGeneratorFactory;
import com.flamingo.session.client.GameEngineClient;
import com.flamingo.session.config.AsyncConfig;
import com.flamingo.session.domain.GameSession;
import com.flamingo.session.domain.GameStatus;
import com.flamingo.session.dto.SseErrorEvent;
import com.flamingo.session.dto.SseGameOverEvent;
import com.flamingo.session.dto.SseMoveEvent;
import com.flamingo.session.dto.engine.EngineGameStateResponse;
import com.flamingo.session.exception.SimulationCapacityExceededException;

@Service
public class SimulationService {

    private static final int BOARD_SIZE = 3;
    private static final int BOARD_CELL_COUNT = BOARD_SIZE * BOARD_SIZE;
    private static final int FIRST_CHAR_INDEX = 0;
    private static final String SSE_EVENT_MOVE = "move";
    private static final String SSE_EVENT_GAME_OVER = "game-over";
    private static final String SSE_EVENT_ERROR = "error";
    private static final String INTERRUPTED_MESSAGE = "Simulation interrupted";

    private final SessionService sessionService;
    private final GameEngineClient gameEngineClient;
    private final MoveGeneratorFactory moveGeneratorFactory;
    private final SseEmitterRegistry sseEmitterRegistry;
    private final Executor simulationExecutor;

    public SimulationService(SessionService sessionService,
                             GameEngineClient gameEngineClient,
                             MoveGeneratorFactory moveGeneratorFactory,
                             SseEmitterRegistry sseEmitterRegistry,
                             @Qualifier(AsyncConfig.SIMULATION_EXECUTOR_BEAN) Executor simulationExecutor) {
        this.sessionService = sessionService;
        this.gameEngineClient = gameEngineClient;
        this.moveGeneratorFactory = moveGeneratorFactory;
        this.sseEmitterRegistry = sseEmitterRegistry;
        this.simulationExecutor = simulationExecutor;
    }

    /**
     * Submit a simulation task to the bounded executor. If the executor's queue
     * is full, the caller is responsible for handling SimulationCapacityExceededException
     * (the controller rolls back markRunning so the session can be retried).
     */
    public void simulate(String sessionId) {
        try {
            simulationExecutor.execute(() -> runSimulation(sessionId));
        } catch (RejectedExecutionException e) {
            throw new SimulationCapacityExceededException(sessionId);
        }
    }

    private void runSimulation(String sessionId) {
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

                sseEmitterRegistry.send(sessionId, SSE_EVENT_MOVE,
                        new SseMoveEvent(moveNumber, player, move[0], move[1], state.board(), state.status()));

                if (state.status() != GameStatus.IN_PROGRESS) break;

                Thread.sleep(session.getMoveDelayMs());
            }

            sseEmitterRegistry.send(sessionId, SSE_EVENT_GAME_OVER,
                    new SseGameOverEvent(state.status(), state.winner(), moveNumber, state.board()));
            sessionService.markFinished(sessionId);
            sseEmitterRegistry.complete(sessionId);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            handleFailure(sessionId, INTERRUPTED_MESSAGE, e);
        } catch (Exception e) {
            handleFailure(sessionId, e.getMessage(), e);
        }
    }

    private void handleFailure(String sessionId, String message, Throwable cause) {
        // Reset RUNNING → CREATED so the session isn't stranded.
        try {
            sessionService.rollbackToCreated(sessionId);
        } catch (Exception ignored) {
            // Best-effort; the SSE error below still fires.
        }
        sseEmitterRegistry.send(sessionId, SSE_EVENT_ERROR, new SseErrorEvent(message));
        sseEmitterRegistry.completeWithError(sessionId, cause);
    }

    private char[][] toCharBoard(String[][] board) {
        char[][] result = new char[BOARD_SIZE][BOARD_SIZE];
        for (int row = 0; row < BOARD_SIZE; row++)
            for (int col = 0; col < BOARD_SIZE; col++)
                result[row][col] = board[row][col].charAt(FIRST_CHAR_INDEX);
        return result;
    }

    private String flatten(String[][] board) {
        StringBuilder sb = new StringBuilder(BOARD_CELL_COUNT);
        for (String[] row : board) for (String cell : row) sb.append(cell);
        return sb.toString();
    }
}
