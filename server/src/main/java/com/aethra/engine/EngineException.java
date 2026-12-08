package com.aethra.engine;

/** The combat engine failed (could not start, timed out, crashed or sent bad JSON). Maps to HTTP 500. */
public class EngineException extends RuntimeException {
    public EngineException(String message) { super(message); }
    public EngineException(String message, Throwable cause) { super(message, cause); }
}
