package com.aethra.engine;

/**
 * Port to the C++ combat engine. The game rules only know this interface, so tests can
 * plug in a fake engine instead of starting a real process.
 */
public interface EngineClient {
    /**
     * Resolves one turn of combat.
     * @throws EngineException if the engine cannot be started, times out, exits with an
     *         error or answers with something that is not the expected JSON
     */
    EngineResponse resolve(EngineRequest request);
}
