package com.flamingo.engine.mapper;

import org.springframework.stereotype.Component;

import com.flamingo.engine.domain.Game;
import com.flamingo.engine.dto.GameStateResponse;
import com.flamingo.engine.service.BoardConverter;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class GameStateMapper {

    private static final char PLAYER_X = 'X';
    private static final char PLAYER_O = 'O';

    private final BoardConverter boardConverter;

    public GameStateResponse toResponse(Game game) {
        char[][] charBoard = boardConverter.toCharBoard(game.getBoardState());
        String[][] board = boardConverter.toStringBoard(charBoard);
        Character winner = switch (game.getStatus()) {
            case X_WINS -> PLAYER_X;
            case O_WINS -> PLAYER_O;
            default -> null;
        };
        return new GameStateResponse(
            game.getId(), board, game.getStatus(), game.getCurrentPlayer(), winner);
    }
}
