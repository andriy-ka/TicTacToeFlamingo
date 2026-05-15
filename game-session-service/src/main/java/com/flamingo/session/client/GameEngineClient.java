package com.flamingo.session.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.flamingo.session.dto.engine.EngineGameStateResponse;
import com.flamingo.session.dto.engine.EngineMakeMoveRequest;
import com.flamingo.session.exception.GameEngineException;

@Component
public class GameEngineClient {

    private static final String GAMES_PATH = "/games";
    private static final String GAME_BY_ID_PATH = GAMES_PATH + "/{id}";
    private static final String MOVE_PATH = GAME_BY_ID_PATH + "/move";
    private static final String CREATE_GAME_FAILED = "Failed to create game: ";
    private static final String MAKE_MOVE_FAILED = "Failed to make move: ";
    private static final String GET_GAME_FAILED = "Failed to get game: ";
    private static final String ENGINE_URL_PROPERTY = "${game.engine.url}";

    private final RestClient restClient;

    public GameEngineClient(@Value(ENGINE_URL_PROPERTY) String engineUrl) {
        this.restClient = RestClient.builder().baseUrl(engineUrl).build();
    }

    public EngineGameStateResponse createGame() {
        try {
            return restClient.post()
                    .uri(GAMES_PATH)
                    .contentType(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(EngineGameStateResponse.class);
        } catch (RestClientException e) {
            throw new GameEngineException(CREATE_GAME_FAILED + e.getMessage());
        }
    }

    public EngineGameStateResponse makeMove(String gameId, Character player, int row, int col) {
        try {
            return restClient.post()
                    .uri(MOVE_PATH, gameId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new EngineMakeMoveRequest(player, row, col))
                    .retrieve()
                    .body(EngineGameStateResponse.class);
        } catch (RestClientException e) {
            throw new GameEngineException(MAKE_MOVE_FAILED + e.getMessage());
        }
    }

    public EngineGameStateResponse getGame(String gameId) {
        try {
            return restClient.get()
                    .uri(GAME_BY_ID_PATH, gameId)
                    .retrieve()
                    .body(EngineGameStateResponse.class);
        } catch (RestClientException e) {
            throw new GameEngineException(GET_GAME_FAILED + e.getMessage());
        }
    }
}
