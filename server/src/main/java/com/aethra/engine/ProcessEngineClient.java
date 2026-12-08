package com.aethra.engine;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Runs the C++ engine as an external process, once per call:
 * start it, write the request JSON to stdin, read the response JSON from stdout.
 * The process is killed if it takes longer than engine.timeout-ms. Every failure is
 * reported as an {@link EngineException}; nothing here can crash the server.
 */
@Component
public class ProcessEngineClient implements EngineClient {
    private static final Logger log = LoggerFactory.getLogger(ProcessEngineClient.class);
    private static final int MAX_OUTPUT_BYTES = 1 << 20;     // never read more than 1 MiB

    private final EngineProperties props;
    private final ObjectMapper mapper;
    // Reads stdout and stderr in parallel so a chatty process can never block on a full pipe.
    private final ExecutorService readers = Executors.newVirtualThreadPerTaskExecutor();

    public ProcessEngineClient(EngineProperties props, ObjectMapper mapper) {
        this.props = props;
        this.mapper = mapper;
    }

    @PreDestroy
    void shutdown() { readers.shutdownNow(); }

    @Override
    public EngineResponse resolve(EngineRequest request) {
        if (props.path() == null || props.path().isBlank())
            throw new EngineException("engine.path is not configured");

        final byte[] input;
        try {
            input = mapper.writeValueAsBytes(request);
        } catch (JsonProcessingException e) {
            throw new EngineException("Could not build the engine request: " + e.getOriginalMessage(), e);
        }

        final Process process;
        try {
            process = new ProcessBuilder(props.path()).start();
        } catch (IOException | RuntimeException e) {
            throw new EngineException("Could not start the combat engine at '" + props.path() + "': " + e.getMessage(), e);
        }

        try {
            Future<byte[]> stdout = readAsync(process.getInputStream());
            Future<byte[]> stderr = readAsync(process.getErrorStream());

            try (OutputStream stdin = process.getOutputStream()) {
                stdin.write(input);
            } catch (IOException e) {
                log.debug("Engine closed stdin early: {}", e.getMessage());   // exit code tells the story
            }

            if (!process.waitFor(props.timeoutMs(), TimeUnit.MILLISECONDS))
                throw new EngineException("The combat engine did not answer within " + props.timeoutMs() + " ms and was stopped");

            String out = text(stdout);
            int exit = process.exitValue();
            if (exit != 0)
                throw new EngineException("The combat engine failed (exit code " + exit + "): " + failureDetail(out, text(stderr)));
            return parse(out);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new EngineException("Interrupted while waiting for the combat engine", e);
        } finally {
            process.destroyForcibly();      // no-op if it already exited; kills it after a timeout
        }
    }

    private Future<byte[]> readAsync(InputStream stream) {
        return readers.submit(() -> stream.readNBytes(MAX_OUTPUT_BYTES));
    }

    private String text(Future<byte[]> f) throws InterruptedException {
        try {
            return new String(f.get(2, TimeUnit.SECONDS), StandardCharsets.UTF_8).trim();
        } catch (ExecutionException | TimeoutException e) {
            throw new EngineException("Could not read the combat engine output", e);
        }
    }

    /** Prefers the engine's own {"error":"..."} message, falls back to stderr / stdout text. */
    private String failureDetail(String out, String err) {
        try {
            String msg = mapper.readTree(out).path("error").asText("");
            if (!msg.isBlank()) return msg;
        } catch (IOException | RuntimeException ignored) { /* not JSON */ }
        String raw = !err.isBlank() ? err : out;
        if (raw.isBlank()) return "no error message";
        return raw.length() > 200 ? raw.substring(0, 200) + "..." : raw;
    }

    private EngineResponse parse(String out) {
        final EngineResponse r;
        try {
            r = mapper.readValue(out, EngineResponse.class);
        } catch (IOException | RuntimeException e) {
            throw new EngineException("The combat engine returned invalid JSON", e);
        }
        if (r == null) throw new EngineException("The combat engine returned an empty answer");
        if (r.error() != null && !r.error().isBlank())
            throw new EngineException("The combat engine reported an error: " + r.error());
        if (Boolean.FALSE.equals(r.success()))
            throw new EngineException("The combat engine refused the move: " + r.summary());
        if (r.damage() == null || r.heal() == null || r.attackerHp() == null || r.defenderHp() == null || r.summary() == null)
            throw new EngineException("The combat engine answer is missing required fields");
        return r;
    }
}
