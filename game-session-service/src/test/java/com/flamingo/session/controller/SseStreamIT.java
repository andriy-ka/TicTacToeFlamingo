package com.flamingo.session.controller;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.reactive.function.client.WebClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.flamingo.session.domain.Difficulty;
import com.flamingo.session.domain.SessionStatus;
import com.flamingo.session.dto.CreateSessionRequest;
import com.flamingo.session.dto.SessionDetailResponse;
import com.flamingo.session.dto.SessionResponse;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.github.tomakehurst.wiremock.stubbing.Scenario;

import reactor.core.publisher.Flux;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class SseStreamIT {

    private static final String POSTGRES_IMAGE = "postgres:16-alpine";
    private static final String GAME_ENGINE_URL_PROPERTY = "game.engine.url";
    private static final String LOCALHOST_URL_PREFIX = "http://localhost:";
    private static final String SESSIONS_PATH = "/sessions";
    private static final String SESSION_STREAM_TEMPLATE = "/sessions/{id}/stream";
    private static final String ENGINE_GAMES_PATH = "/games";
    private static final String GID = "sse-game-id";
    private static final String ENGINE_GAME_BY_ID_PATH = ENGINE_GAMES_PATH + "/" + GID;
    private static final String ENGINE_MOVE_PATH = ENGINE_GAME_BY_ID_PATH + "/move";
    private static final String EVENT_MOVE = "move";
    private static final String EVENT_GAME_OVER = "game-over";
    private static final String SCENARIO_NAME = "xwins5";
    private static final String SCENARIO_STATE_2 = "s2";
    private static final String SCENARIO_STATE_3 = "s3";
    private static final String SCENARIO_STATE_4 = "s4";
    private static final String SCENARIO_STATE_5 = "s5";
    private static final String EMPTY_BOARD = "         ";
    private static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    private static final String STATUS_X_WINS = "X_WINS";
    private static final String PLAYER_X = "X";
    private static final String PLAYER_O = "O";
    private static final int EXPECTED_MOVE_COUNT = 5;
    private static final int EXPECTED_GAME_OVER_COUNT = 1;
    private static final int MOVE_DELAY_MS = 300;
    private static final int SSE_CONNECT_WAIT_MS = 500;
    private static final Duration STREAM_TIMEOUT = Duration.ofSeconds(30);

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(POSTGRES_IMAGE);

    static WireMockServer wireMock;

    @LocalServerPort
    int port;

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        wireMock = new WireMockServer(WireMockConfiguration.wireMockConfig().dynamicPort());
        wireMock.start();
        r.add(GAME_ENGINE_URL_PROPERTY, () -> LOCALHOST_URL_PREFIX + wireMock.port());
    }

    @AfterAll
    static void stopWireMock() { wireMock.stop(); }

    @BeforeEach
    void reset() { wireMock.resetAll(); }

    @Autowired
    TestRestTemplate rest;

    private void stubXWinsIn5() {
        wireMock.stubFor(post(urlEqualTo(ENGINE_GAMES_PATH))
                .willReturn(okJson(state(GID, EMPTY_BOARD, STATUS_IN_PROGRESS, PLAYER_X, null))));

        wireMock.stubFor(get(urlEqualTo(ENGINE_GAME_BY_ID_PATH))
                .willReturn(okJson(state(GID, EMPTY_BOARD, STATUS_IN_PROGRESS, PLAYER_X, null))));

        wireMock.stubFor(post(urlEqualTo(ENGINE_MOVE_PATH))
                .inScenario(SCENARIO_NAME).whenScenarioStateIs(Scenario.STARTED)
                .willReturn(okJson(state(GID, "X        ", STATUS_IN_PROGRESS, PLAYER_O, null)))
                .willSetStateTo(SCENARIO_STATE_2));
        wireMock.stubFor(post(urlEqualTo(ENGINE_MOVE_PATH))
                .inScenario(SCENARIO_NAME).whenScenarioStateIs(SCENARIO_STATE_2)
                .willReturn(okJson(state(GID, "X   O    ", STATUS_IN_PROGRESS, PLAYER_X, null)))
                .willSetStateTo(SCENARIO_STATE_3));
        wireMock.stubFor(post(urlEqualTo(ENGINE_MOVE_PATH))
                .inScenario(SCENARIO_NAME).whenScenarioStateIs(SCENARIO_STATE_3)
                .willReturn(okJson(state(GID, "XX  O    ", STATUS_IN_PROGRESS, PLAYER_O, null)))
                .willSetStateTo(SCENARIO_STATE_4));
        wireMock.stubFor(post(urlEqualTo(ENGINE_MOVE_PATH))
                .inScenario(SCENARIO_NAME).whenScenarioStateIs(SCENARIO_STATE_4)
                .willReturn(okJson(state(GID, "XX  OO   ", STATUS_IN_PROGRESS, PLAYER_X, null)))
                .willSetStateTo(SCENARIO_STATE_5));
        wireMock.stubFor(post(urlEqualTo(ENGINE_MOVE_PATH))
                .inScenario(SCENARIO_NAME).whenScenarioStateIs(SCENARIO_STATE_5)
                .willReturn(okJson(state(GID, "XXXOO    ", STATUS_X_WINS, null, PLAYER_X))));
    }

    private String state(String gid, String flat, String status, String cp, String winner) {
        return """
                {"gameId":"%s",
                 "board":[["%s","%s","%s"],["%s","%s","%s"],["%s","%s","%s"]],
                 "status":"%s",
                 "currentPlayer":%s,
                 "winner":%s}
                """.formatted(gid,
                flat.charAt(0), flat.charAt(1), flat.charAt(2),
                flat.charAt(3), flat.charAt(4), flat.charAt(5),
                flat.charAt(6), flat.charAt(7), flat.charAt(8),
                status,
                cp == null ? "null" : "\"" + cp + "\"",
                winner == null ? "null" : "\"" + winner + "\"");
    }

    @Test
    void full_game_sse_stream_delivers_5_moves_then_game_over() throws InterruptedException {
        stubXWinsIn5();

        String sessionId = rest.postForObject(SESSIONS_PATH,
                new CreateSessionRequest(Difficulty.EASY, MOVE_DELAY_MS),
                SessionResponse.class).sessionId();

        WebClient client = WebClient.create(LOCALHOST_URL_PREFIX + port);
        Flux<ServerSentEvent<String>> stream = client.get()
                .uri(SESSION_STREAM_TEMPLATE, sessionId)
                .retrieve()
                .bodyToFlux(new ParameterizedTypeReference<ServerSentEvent<String>>() {});

        var events = stream
                .takeUntil(e -> EVENT_GAME_OVER.equals(e.event()))
                .timeout(STREAM_TIMEOUT)
                .collectList()
                .toFuture();

        // Let SSE connection establish before starting simulation
        Thread.sleep(SSE_CONNECT_WAIT_MS);
        rest.postForEntity(SESSIONS_PATH + "/" + sessionId + "/simulate", null, Void.class);

        List<ServerSentEvent<String>> received = events.join();

        long moveCount = received.stream().filter(e -> EVENT_MOVE.equals(e.event())).count();
        long gameOverCount = received.stream().filter(e -> EVENT_GAME_OVER.equals(e.event())).count();

        assertThat(moveCount).isEqualTo(EXPECTED_MOVE_COUNT);
        assertThat(gameOverCount).isEqualTo(EXPECTED_GAME_OVER_COUNT);
        ServerSentEvent<String> last = received.get(received.size() - 1);
        assertThat(last.event()).isEqualTo(EVENT_GAME_OVER);
        assertThat(last.data()).contains(STATUS_X_WINS);

        SessionDetailResponse detail = rest.getForObject(
                SESSIONS_PATH + "/" + sessionId, SessionDetailResponse.class);
        assertThat(detail.status()).isEqualTo(SessionStatus.FINISHED);
        assertThat(detail.moves()).hasSize(EXPECTED_MOVE_COUNT);
    }
}
