package com.flamingo.session.controller;

import com.flamingo.session.domain.GameSession;
import com.flamingo.session.dto.CreateSessionRequest;
import com.flamingo.session.dto.SessionDetailResponse;
import com.flamingo.session.dto.SessionResponse;
import com.flamingo.session.service.SessionService;
import com.flamingo.session.service.SimulationService;
import com.flamingo.session.service.SseEmitterRegistry;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/sessions")
@CrossOrigin(origins = "http://localhost:8080")
@RequiredArgsConstructor
public class SessionController {

    private final SessionService sessionService;
    private final SimulationService simulationService;
    private final SseEmitterRegistry sseEmitterRegistry;

    @PostMapping
    public ResponseEntity<SessionResponse> create(@RequestBody @Valid CreateSessionRequest request) {
        GameSession session = sessionService.createSession(request.difficulty(), request.moveDelayMs());
        return ResponseEntity.status(HttpStatus.CREATED).body(SessionResponse.from(session));
    }

    @PostMapping("/{sessionId}/simulate")
    public ResponseEntity<Void> simulate(@PathVariable String sessionId) {
        sessionService.markRunning(sessionId);
        simulationService.simulate(sessionId);
        return ResponseEntity.accepted().build();
    }

    @GetMapping(value = "/{sessionId}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable String sessionId) {
        sessionService.getOrThrow(sessionId);
        return sseEmitterRegistry.register(sessionId);
    }

    @GetMapping("/{sessionId}")
    public SessionDetailResponse get(@PathVariable String sessionId) {
        return sessionService.getDetail(sessionId);
    }
}
