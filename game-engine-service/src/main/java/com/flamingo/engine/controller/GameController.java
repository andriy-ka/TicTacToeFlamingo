package com.flamingo.engine.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.flamingo.engine.dto.GameStateResponse;
import com.flamingo.engine.dto.MakeMoveRequest;
import com.flamingo.engine.mapper.GameStateMapper;
import com.flamingo.engine.service.GameService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping(GameController.GAMES_BASE_PATH)
@RequiredArgsConstructor
public class GameController {

    public static final String GAMES_BASE_PATH = "/games";
    public static final String GAME_ID_PATH = "/{gameId}";
    public static final String MOVE_PATH = GAME_ID_PATH + "/move";

    private final GameService gameService;
    private final GameStateMapper gameStateMapper;

    @PostMapping
    public ResponseEntity<GameStateResponse> createGame() {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(gameStateMapper.toResponse(gameService.createGame()));
    }

    @PostMapping(MOVE_PATH)
    public GameStateResponse makeMove(@PathVariable String gameId,
                                      @RequestBody @Valid MakeMoveRequest request) {
        return gameStateMapper.toResponse(gameService.makeMove(gameId, request.player(), request.row(), request.col()));
    }

    @GetMapping(GAME_ID_PATH)
    public GameStateResponse getGame(@PathVariable String gameId) {
        return gameStateMapper.toResponse(gameService.getGame(gameId));
    }
}
