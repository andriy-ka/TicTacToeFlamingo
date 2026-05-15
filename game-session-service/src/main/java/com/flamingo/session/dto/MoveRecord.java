package com.flamingo.session.dto;

import com.flamingo.session.domain.GameStatus;
import com.flamingo.session.domain.Move;

public record MoveRecord(int moveNumber, char player, int row, int col,
                          String boardState, GameStatus gameStatus) {
    public static MoveRecord from(Move m) {
        return new MoveRecord(m.getMoveNumber(), m.getPlayer(), m.getRow(),
            m.getCol(), m.getBoardState(), m.getGameStatus());
    }
}
