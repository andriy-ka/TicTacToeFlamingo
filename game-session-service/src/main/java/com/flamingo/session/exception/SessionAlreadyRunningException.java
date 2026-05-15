package com.flamingo.session.exception;

public class SessionAlreadyRunningException extends RuntimeException {
    public SessionAlreadyRunningException(String id) { super("Session " + id + " is already running"); }
}
