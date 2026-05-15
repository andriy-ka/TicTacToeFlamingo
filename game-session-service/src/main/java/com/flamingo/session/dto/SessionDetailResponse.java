package com.flamingo.session.dto;

import com.flamingo.session.domain.Difficulty;
import com.flamingo.session.domain.GameSession;
import com.flamingo.session.domain.SessionStatus;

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
