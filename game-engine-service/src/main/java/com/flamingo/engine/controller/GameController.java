package com.flamingo.engine.controller;

import com.flamingo.engine.domain.Game;
import com.flamingo.engine.dto.GameStateResponse;
import com.flamingo.engine.dto.MakeMoveRequest;
import com.flamingo.engine.service.BoardConverter;
import com.flamingo.engine.service.GameService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/games")
@RequiredArgsConstructor
public class GameController {

    private final GameService gameService;
    private final BoardConverter boardConverter;

    @PostMapping
    public ResponseEntity<GameStateResponse> createGame() {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(toResponse(gameService.createGame()));
    }

    @PostMapping("/{gameId}/move")
    public GameStateResponse makeMove(@PathVariable String gameId,
                                      @RequestBody @Valid MakeMoveRequest request) {
        return toResponse(gameService.makeMove(gameId, request.player(), request.row(), request.col()));
    }

    @GetMapping("/{gameId}")
    public GameStateResponse getGame(@PathVariable String gameId) {
        return toResponse(gameService.getGame(gameId));
    }

    private GameStateResponse toResponse(Game game) {
        char[][] charBoard = boardConverter.toCharBoard(game.getBoardState());
        String[][] board = boardConverter.toStringBoard(charBoard);
        Character winner = switch (game.getStatus()) {
            case X_WINS -> 'X';
            case O_WINS -> 'O';
            default -> null;
        };
        return new GameStateResponse(
            game.getId(), board, game.getStatus(), game.getCurrentPlayer(), winner);
    }
}
