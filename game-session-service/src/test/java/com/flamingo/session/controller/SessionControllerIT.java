package com.flamingo.session.controller;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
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

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class SessionControllerIT {

    private static final String POSTGRES_IMAGE = "postgres:16-alpine";
    private static final String SESSIONS_PATH = "/sessions";
    private static final String UNKNOWN_SESSION_PATH = SESSIONS_PATH + "/unknown";
    private static final String UNKNOWN_SIMULATE_PATH = SESSIONS_PATH + "/no-such-id/simulate";
    private static final String SIMULATE_SUFFIX = "/simulate";
    private static final String ENGINE_GAMES_PATH = "/games";
    private static final String ENGINE_GAMES_PATTERN = "/games/.*";
    private static final String GAME_ENGINE_URL_PROPERTY = "game.engine.url";
    private static final String LOCALHOST_URL_PREFIX = "http://localhost:";
    private static final String CONTENT_TYPE_HEADER = "Content-Type";
    private static final String APPLICATION_JSON = "application/json";
    private static final int DEFAULT_MOVE_DELAY_MS = 100;
    private static final int CUSTOM_MOVE_DELAY_MS = 500;
    private static final int SLOW_RESPONSE_DELAY_MS = 5000;
    private static final int RUNNING_STATE_WAIT_MS = 100;
    private static final int HTTP_CREATED = 201;
    private static final int HTTP_OK = 200;

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(POSTGRES_IMAGE);

    static WireMockServer wireMock;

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
    private TestRestTemplate rest;

    private void stubCreateGame(String gameId) {
        wireMock.stubFor(post(urlEqualTo(ENGINE_GAMES_PATH))
                .willReturn(aResponse().withStatus(HTTP_CREATED)
                        .withHeader(CONTENT_TYPE_HEADER, APPLICATION_JSON)
                        .withBody(emptyBoardJson(gameId))));
    }

    private String emptyBoardJson(String gameId) {
        return """
                {"gameId":"%s",
                 "board":[[" "," "," "],[" "," "," "],[" "," "," "]],
                 "status":"IN_PROGRESS","currentPlayer":"X","winner":null}
                """.formatted(gameId);
    }

    @Test
    void createSession_returns201_and_stores_gameId() {
        stubCreateGame("engine-game-1");
        CreateSessionRequest req = new CreateSessionRequest(Difficulty.EASY, CUSTOM_MOVE_DELAY_MS);

        ResponseEntity<SessionResponse> res =
                rest.postForEntity(SESSIONS_PATH, req, SessionResponse.class);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(res.getBody().gameId()).isEqualTo("engine-game-1");
        assertThat(res.getBody().difficulty()).isEqualTo(Difficulty.EASY);
        assertThat(res.getBody().status()).isEqualTo(SessionStatus.CREATED);
        assertThat(res.getBody().sessionId()).isNotBlank();
    }

    @Test
    void simulate_returns202() {
        stubCreateGame("engine-game-2");
        String sessionId = createSession(Difficulty.EASY);

        ResponseEntity<Void> res = rest.postForEntity(
                simulatePath(sessionId), null, Void.class);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
    }

    @Test
    void simulate_unknown_session_returns404() {
        ResponseEntity<String> res = rest.postForEntity(
                UNKNOWN_SIMULATE_PATH, null, String.class);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void getSession_returns_session_detail() {
        stubCreateGame("engine-game-3");
        String sessionId = createSession(Difficulty.HARD);

        ResponseEntity<SessionDetailResponse> res =
                rest.getForEntity(sessionPath(sessionId), SessionDetailResponse.class);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(res.getBody().sessionId()).isEqualTo(sessionId);
        assertThat(res.getBody().difficulty()).isEqualTo(Difficulty.HARD);
        assertThat(res.getBody().moves()).isEmpty();
    }

    @Test
    void getSession_unknown_returns404() {
        ResponseEntity<String> res = rest.getForEntity(UNKNOWN_SESSION_PATH, String.class);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void simulate_already_running_returns409() throws InterruptedException {
        stubCreateGame("engine-game-4");
        wireMock.stubFor(get(urlMatching(ENGINE_GAMES_PATTERN))
                .willReturn(aResponse().withStatus(HTTP_OK)
                        .withHeader(CONTENT_TYPE_HEADER, APPLICATION_JSON)
                        .withBody(emptyBoardJson("engine-game-4"))
                        .withFixedDelay(SLOW_RESPONSE_DELAY_MS)));

        String sessionId = createSession(Difficulty.EASY);
        rest.postForEntity(simulatePath(sessionId), null, Void.class);
        Thread.sleep(RUNNING_STATE_WAIT_MS);

        ResponseEntity<String> res = rest.postForEntity(
                simulatePath(sessionId), null, String.class);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    private String createSession(Difficulty difficulty) {
        return rest.postForObject(SESSIONS_PATH,
                new CreateSessionRequest(difficulty, DEFAULT_MOVE_DELAY_MS), SessionResponse.class).sessionId();
    }

    private static String sessionPath(String sessionId) {
        return SESSIONS_PATH + "/" + sessionId;
    }

    private static String simulatePath(String sessionId) {
        return sessionPath(sessionId) + SIMULATE_SUFFIX;
    }
}
