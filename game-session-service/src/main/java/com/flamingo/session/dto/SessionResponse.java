package com.flamingo.session.dto;

import com.flamingo.session.domain.Difficulty;
import com.flamingo.session.domain.GameSession;
import com.flamingo.session.domain.SessionStatus;

import java.time.Instant;

public record SessionResponse(
    String sessionId, String gameId, Difficulty difficulty,
    int moveDelayMs, SessionStatus status, Instant createdAt
) {
    public static SessionResponse from(GameSession s) {
        return new SessionResponse(s.getId(), s.getGameId(), s.getDifficulty(),
            s.getMoveDelayMs(), s.getStatus(), s.getCreatedAt());
    }
}
