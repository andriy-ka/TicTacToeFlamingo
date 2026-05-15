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
