package com.flamingo.engine.service;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.flamingo.engine.domain.Game;
import com.flamingo.engine.domain.GameStatus;
import com.flamingo.engine.exception.GameNotFoundException;
import com.flamingo.engine.repository.GameRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GameService {

    private static final char PLAYER_X = 'X';
    private static final char PLAYER_O = 'O';

    private final GameRepository gameRepository;
    private final BoardConverter boardConverter;
    private final MoveValidator moveValidator;
    private final WinDetector winDetector;

    public Game createGame() {
        Game game = Game.newGame(UUID.randomUUID().toString());
        return gameRepository.save(game);
    }

    @Transactional
    public Game makeMove(String gameId, char player, int row, int col) {
        Game game = gameRepository.findById(gameId)
            .orElseThrow(() -> new GameNotFoundException(gameId));

        char[][] board = boardConverter.toCharBoard(game.getBoardState());
        moveValidator.validate(board, game.getStatus(), player, row, col);

        board[row][col] = player;
        GameStatus newStatus = winDetector.detect(board);

        game.setBoardState(boardConverter.toFlattened(board));
        game.setStatus(newStatus);
        game.setCurrentPlayer(newStatus == GameStatus.IN_PROGRESS
            ? (player == PLAYER_X ? PLAYER_O : PLAYER_X)
            : null);

        return gameRepository.save(game);
    }

    @Transactional(readOnly = true)
    public Game getGame(String gameId) {
        return gameRepository.findById(gameId)
            .orElseThrow(() -> new GameNotFoundException(gameId));
    }
}
