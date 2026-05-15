package com.flamingo.session.controller;

import com.flamingo.session.domain.Difficulty;
import com.flamingo.session.domain.SessionStatus;
import com.flamingo.session.dto.CreateSessionRequest;
import com.flamingo.session.dto.SessionDetailResponse;
import com.flamingo.session.dto.SessionResponse;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import org.junit.jupiter.api.*;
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
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class SseStreamIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    static WireMockServer wireMock;

    @LocalServerPort
    int port;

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
    TestRestTemplate rest;

    private static final String GID = "sse-game-id";

    private void stubXWinsIn5() {
        wireMock.stubFor(post(urlEqualTo("/games"))
                .willReturn(okJson(state(GID, "         ", "IN_PROGRESS", "X", null))));

        wireMock.stubFor(get(urlEqualTo("/games/" + GID))
                .willReturn(okJson(state(GID, "         ", "IN_PROGRESS", "X", null))));

        String sc = "xwins5";
        wireMock.stubFor(post(urlEqualTo("/games/" + GID + "/move"))
                .inScenario(sc).whenScenarioStateIs(Scenario.STARTED)
                .willReturn(okJson(state(GID, "X        ", "IN_PROGRESS", "O", null)))
                .willSetStateTo("s2"));
        wireMock.stubFor(post(urlEqualTo("/games/" + GID + "/move"))
                .inScenario(sc).whenScenarioStateIs("s2")
                .willReturn(okJson(state(GID, "X   O    ", "IN_PROGRESS", "X", null)))
                .willSetStateTo("s3"));
        wireMock.stubFor(post(urlEqualTo("/games/" + GID + "/move"))
                .inScenario(sc).whenScenarioStateIs("s3")
                .willReturn(okJson(state(GID, "XX  O    ", "IN_PROGRESS", "O", null)))
                .willSetStateTo("s4"));
        wireMock.stubFor(post(urlEqualTo("/games/" + GID + "/move"))
                .inScenario(sc).whenScenarioStateIs("s4")
                .willReturn(okJson(state(GID, "XX  OO   ", "IN_PROGRESS", "X", null)))
                .willSetStateTo("s5"));
        wireMock.stubFor(post(urlEqualTo("/games/" + GID + "/move"))
                .inScenario(sc).whenScenarioStateIs("s5")
                .willReturn(okJson(state(GID, "XXXOO    ", "X_WINS", null, "X"))));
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

        String sessionId = rest.postForObject("/sessions",
                new CreateSessionRequest(Difficulty.EASY, 300),
                SessionResponse.class).sessionId();

        WebClient client = WebClient.create("http://localhost:" + port);
        Flux<ServerSentEvent<String>> stream = client.get()
                .uri("/sessions/{id}/stream", sessionId)
                .retrieve()
                .bodyToFlux(new ParameterizedTypeReference<ServerSentEvent<String>>() {});

        var events = stream
                .takeUntil(e -> "game-over".equals(e.event()))
                .timeout(Duration.ofSeconds(30))
                .collectList()
                .toFuture();

        // Let SSE connection establish before starting simulation
        Thread.sleep(500);
        rest.postForEntity("/sessions/" + sessionId + "/simulate", null, Void.class);

        List<ServerSentEvent<String>> received = events.join();

        long moveCount = received.stream().filter(e -> "move".equals(e.event())).count();
        long gameOverCount = received.stream().filter(e -> "game-over".equals(e.event())).count();

        assertThat(moveCount).isEqualTo(5);
        assertThat(gameOverCount).isEqualTo(1);
        ServerSentEvent<String> last = received.get(received.size() - 1);
        assertThat(last.event()).isEqualTo("game-over");
        assertThat(last.data()).contains("X_WINS");

        SessionDetailResponse detail = rest.getForObject(
                "/sessions/" + sessionId, SessionDetailResponse.class);
        assertThat(detail.status()).isEqualTo(SessionStatus.FINISHED);
        assertThat(detail.moves()).hasSize(5);
    }
}
