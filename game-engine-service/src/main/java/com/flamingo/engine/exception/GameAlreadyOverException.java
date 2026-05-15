package com.flamingo.engine.exception;

public class GameAlreadyOverException extends RuntimeException {
    public GameAlreadyOverException(String gameId) {
        super("Game " + gameId + " is already over");
    }
}
