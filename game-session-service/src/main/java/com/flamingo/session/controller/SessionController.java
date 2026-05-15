package com.flamingo.session.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.flamingo.session.domain.GameSession;
import com.flamingo.session.dto.CreateSessionRequest;
import com.flamingo.session.dto.SessionDetailResponse;
import com.flamingo.session.dto.SessionResponse;
import com.flamingo.session.exception.SimulationCapacityExceededException;
import com.flamingo.session.service.CreateSessionRateLimiter;
import com.flamingo.session.service.SessionService;
import com.flamingo.session.service.SimulationService;
import com.flamingo.session.service.SseEmitterRegistry;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping(SessionController.SESSIONS_BASE_PATH)
@CrossOrigin(origins = SessionController.UI_ORIGIN)
@RequiredArgsConstructor
public class SessionController {

    public static final String SESSIONS_BASE_PATH = "/sessions";
    public static final String SESSION_ID_PATH = "/{sessionId}";
    public static final String SIMULATE_PATH = SESSION_ID_PATH + "/simulate";
    public static final String STREAM_PATH = SESSION_ID_PATH + "/stream";
    public static final String UI_ORIGIN = "http://localhost:8080";

    private final SessionService sessionService;
    private final SimulationService simulationService;
    private final SseEmitterRegistry sseEmitterRegistry;
    private final CreateSessionRateLimiter createSessionRateLimiter;

    @PostMapping
    public ResponseEntity<SessionResponse> create(@RequestBody @Valid CreateSessionRequest request,
                                                  HttpServletRequest httpRequest) {
        createSessionRateLimiter.checkAllowed(httpRequest.getRemoteAddr());
        GameSession session = sessionService.createSession(request.difficulty(), request.moveDelayMs());
        return ResponseEntity.status(HttpStatus.CREATED).body(SessionResponse.from(session));
    }

    @PostMapping(SIMULATE_PATH)
    public ResponseEntity<Void> simulate(@PathVariable String sessionId) {
        sessionService.markRunning(sessionId);
        try {
            simulationService.simulate(sessionId);
        } catch (SimulationCapacityExceededException e) {
            // Executor is saturated — rewind so the client can retry.
            sessionService.rollbackToCreated(sessionId);
            throw e;
        }
        return ResponseEntity.accepted().build();
    }

    @GetMapping(value = STREAM_PATH, produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable String sessionId) {
        sessionService.getOrThrow(sessionId);
        return sseEmitterRegistry.register(sessionId);
    }

    @GetMapping(SESSION_ID_PATH)
    public SessionDetailResponse get(@PathVariable String sessionId) {
        return sessionService.getDetail(sessionId);
    }
}
