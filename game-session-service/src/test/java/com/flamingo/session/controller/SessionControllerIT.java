package com.flamingo.session.controller;

import com.flamingo.session.domain.Difficulty;
import com.flamingo.session.domain.SessionStatus;
import com.flamingo.session.dto.CreateSessionRequest;
import com.flamingo.session.dto.SessionDetailResponse;
import com.flamingo.session.dto.SessionResponse;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.*;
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

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class SessionControllerIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    static WireMockServer wireMock;

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        wireMock = new WireMockServer(WireMockConfiguration.wireMockConfig().dynamicPort());
        wireMock.start();
        r.add("game.engine.url", () -> "http://localhost:" + wireMock.port());
    }

    @AfterAll
    static void stopWireMock() { wireMock.stop(); }

    @BeforeEach
    void reset() { wireMock.resetAll(); }

    @Autowired
    private TestRestTemplate rest;

    private void stubCreateGame(String gameId) {
        wireMock.stubFor(post(urlEqualTo("/games"))
                .willReturn(aResponse().withStatus(201)
                        .withHeader("Content-Type", "application/json")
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
        CreateSessionRequest req = new CreateSessionRequest(Difficulty.EASY, 500);

        ResponseEntity<SessionResponse> res =
                rest.postForEntity("/sessions", req, SessionResponse.class);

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
                "/sessions/" + sessionId + "/simulate", null, Void.class);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
    }

    @Test
    void simulate_unknown_session_returns404() {
        ResponseEntity<String> res = rest.postForEntity(
                "/sessions/no-such-id/simulate", null, String.class);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void getSession_returns_session_detail() {
        stubCreateGame("engine-game-3");
        String sessionId = createSession(Difficulty.HARD);

        ResponseEntity<SessionDetailResponse> res =
                rest.getForEntity("/sessions/" + sessionId, SessionDetailResponse.class);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(res.getBody().sessionId()).isEqualTo(sessionId);
        assertThat(res.getBody().difficulty()).isEqualTo(Difficulty.HARD);
        assertThat(res.getBody().moves()).isEmpty();
    }

    @Test
    void getSession_unknown_returns404() {
        ResponseEntity<String> res = rest.getForEntity("/sessions/unknown", String.class);
        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void simulate_already_running_returns409() throws InterruptedException {
        stubCreateGame("engine-game-4");
        wireMock.stubFor(get(urlMatching("/games/.*"))
                .willReturn(aResponse().withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(emptyBoardJson("engine-game-4"))
                        .withFixedDelay(5000)));

        String sessionId = createSession(Difficulty.EASY);
        rest.postForEntity("/sessions/" + sessionId + "/simulate", null, Void.class);
        Thread.sleep(100);

        ResponseEntity<String> res = rest.postForEntity(
                "/sessions/" + sessionId + "/simulate", null, String.class);

        assertThat(res.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    private String createSession(Difficulty difficulty) {
        return rest.postForObject("/sessions",
                new CreateSessionRequest(difficulty, 100), SessionResponse.class).sessionId();
    }
}
