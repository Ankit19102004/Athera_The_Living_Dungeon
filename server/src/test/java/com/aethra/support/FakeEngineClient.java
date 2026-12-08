package com.aethra.support;

import com.aethra.engine.EngineClient;
import com.aethra.engine.EngineException;
import com.aethra.engine.EngineRequest;
import com.aethra.engine.EngineResponse;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * A scripted stand-in for the C++ engine: returns the queued responses in order and records
 * every request it receives, so tests can check what the game rules sent.
 */
public class FakeEngineClient implements EngineClient {
    public final List<EngineRequest> calls = new ArrayList<>();
    private final Deque<EngineResponse> script = new ArrayDeque<>();
    private EngineException failure;

    public FakeEngineClient enqueue(EngineResponse response) { script.add(response); return this; }
    public FakeEngineClient failWith(EngineException e) { this.failure = e; return this; }
    public void reset() { calls.clear(); script.clear(); failure = null; }

    @Override
    public EngineResponse resolve(EngineRequest request) {
        calls.add(request);
        if (failure != null) throw failure;
        if (script.isEmpty()) throw new IllegalStateException("FakeEngineClient: no response queued");
        return script.poll();
    }
}
