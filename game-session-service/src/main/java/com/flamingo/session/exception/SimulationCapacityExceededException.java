package com.flamingo.session.exception;

public class SimulationCapacityExceededException extends RuntimeException {
    public SimulationCapacityExceededException(String sessionId) {
        super("Simulation capacity exceeded — try again shortly. sessionId=" + sessionId);
    }
}
