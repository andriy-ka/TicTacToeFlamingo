package com.flamingo.session.service;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.flamingo.session.client.GameEngineClient;
import com.flamingo.session.domain.*;
import com.flamingo.session.dto.SessionDetailResponse;
import com.flamingo.session.dto.engine.EngineGameStateResponse;
import com.flamingo.session.exception.SessionAlreadyRunningException;
import com.flamingo.session.exception.SessionNotFoundException;
import com.flamingo.session.repository.MoveRepository;
import com.flamingo.session.repository.SessionRepository;

import lombok.RequiredArgsConstructor;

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

    /**
     * Roll back a session from RUNNING to CREATED so the client can retry.
     * Called when the async simulation is rejected by the executor or throws
     * before reaching markFinished.
     */
    @Transactional
    public void rollbackToCreated(String sessionId) {
        sessionRepository.findById(sessionId).ifPresent(session -> {
            if (session.getStatus() == SessionStatus.RUNNING) {
                session.setStatus(SessionStatus.CREATED);
                sessionRepository.save(session);
            }
        });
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
