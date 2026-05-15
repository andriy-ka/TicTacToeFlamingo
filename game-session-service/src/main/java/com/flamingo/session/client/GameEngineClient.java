package com.flamingo.session.client;

import com.flamingo.session.dto.engine.EngineGameStateResponse;
import com.flamingo.session.dto.engine.EngineMakeMoveRequest;
import com.flamingo.session.exception.GameEngineException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Component
public class GameEngineClient {

    private final RestClient restClient;

    public GameEngineClient(@Value("${game.engine.url}") String engineUrl) {
        this.restClient = RestClient.builder().baseUrl(engineUrl).build();
    }

    public EngineGameStateResponse createGame() {
        try {
            return restClient.post()
                    .uri("/games")
                    .contentType(MediaType.APPLICATION_JSON)
                    .retrieve()
                    .body(EngineGameStateResponse.class);
        } catch (RestClientException e) {
            throw new GameEngineException("Failed to create game: " + e.getMessage());
        }
    }

    public EngineGameStateResponse makeMove(String gameId, Character player, int row, int col) {
        try {
            return restClient.post()
                    .uri("/games/{id}/move", gameId)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new EngineMakeMoveRequest(player, row, col))
                    .retrieve()
                    .body(EngineGameStateResponse.class);
        } catch (RestClientException e) {
            throw new GameEngineException("Failed to make move: " + e.getMessage());
        }
    }

    public EngineGameStateResponse getGame(String gameId) {
        try {
            return restClient.get()
                    .uri("/games/{id}", gameId)
                    .retrieve()
                    .body(EngineGameStateResponse.class);
        } catch (RestClientException e) {
            throw new GameEngineException("Failed to get game: " + e.getMessage());
        }
    }
}
