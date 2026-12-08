package com.aethra.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.aethra.engine.EngineRequest.Combatant;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests the real process handling with tiny shell scripts that pretend to be the engine
 * (Linux / macOS only): normal answer, timeout, crash, bad JSON, missing program.
 */
class ProcessEngineClientTest {
    @TempDir Path dir;

    private static final String OK =
            "{\"damage\":7,\"heal\":0,\"attacker_hp\":40,\"defender_hp\":8,\"summary\":\"Warrior slashes Slime for 7.\"}";

    private final EngineRequest request = new EngineRequest(
            new Combatant("Warrior", 40, null, "Slash", null, null, null, null, null, null, null),
            new Combatant("Slime", 15, null, null, null, null, null, null, null, null, null), 42);

    @BeforeEach
    void onlyOnUnix() { assumeTrue(File.separatorChar == '/', "needs /bin/sh"); }

    private EngineClient engineScript(String body, long timeoutMs) throws Exception {
        Path script = dir.resolve("engine.sh");
        Files.writeString(script, "#!/bin/sh\n" + body + "\n");
        assertThat(script.toFile().setExecutable(true)).isTrue();
        return new ProcessEngineClient(new EngineProperties(script.toString(), timeoutMs), new ObjectMapper());
    }

    @Test
    void writesTheRequestToStdinAndParsesTheResponse() throws Exception {
        Path received = dir.resolve("stdin.json");
        EngineClient client = engineScript("cat > '" + received + "'; echo '" + OK + "'", 2000);

        EngineResponse r = client.resolve(request);

        assertThat(r.damage()).isEqualTo(7);
        assertThat(r.heal()).isZero();
        assertThat(r.attackerHp()).isEqualTo(40);
        assertThat(r.defenderHp()).isEqualTo(8);
        assertThat(r.summary()).isEqualTo("Warrior slashes Slime for 7.");
        // exactly the contract's request
        assertThat(Files.readString(received)).isEqualTo(
                "{\"attacker\":{\"name\":\"Warrior\",\"hp\":40,\"power\":\"Slash\"},"
                + "\"defender\":{\"name\":\"Slime\",\"hp\":15},\"seed\":42}");
    }

    @Test
    void extraFieldsInTheResponseAreIgnored() throws Exception {
        EngineClient client = engineScript("cat >/dev/null; echo '"
                + OK.replace("}", ",\"success\":true,\"defender_defeated\":false}") + "'", 2000);
        assertThat(client.resolve(request).defenderHp()).isEqualTo(8);
    }

    @Test
    void killsTheProcessWhenItIsTooSlow() throws Exception {
        EngineClient client = engineScript("exec sleep 10", 300);
        long start = System.nanoTime();
        assertThatThrownBy(() -> client.resolve(request))
                .isInstanceOf(EngineException.class).hasMessageContaining("did not answer within 300 ms");
        assertThat((System.nanoTime() - start) / 1_000_000).isLessThan(3000);
    }

    @Test
    void anErrorExitReportsTheEnginesOwnMessage() throws Exception {
        EngineClient client = engineScript("cat >/dev/null; echo '{\"error\":\"unknown power\"}'; exit 1", 2000);
        assertThatThrownBy(() -> client.resolve(request))
                .isInstanceOf(EngineException.class).hasMessageContaining("exit code 1").hasMessageContaining("unknown power");
    }

    @Test
    void aCrashWithOnlyStderrStillGivesAClearMessage() throws Exception {
        EngineClient client = engineScript("cat >/dev/null; echo 'segfault' >&2; exit 139", 2000);
        assertThatThrownBy(() -> client.resolve(request))
                .isInstanceOf(EngineException.class).hasMessageContaining("exit code 139").hasMessageContaining("segfault");
    }

    @Test
    void invalidJsonIsAnEngineException() throws Exception {
        EngineClient client = engineScript("cat >/dev/null; echo 'this is not json'", 2000);
        assertThatThrownBy(() -> client.resolve(request))
                .isInstanceOf(EngineException.class).hasMessageContaining("invalid JSON");
    }

    @Test
    void aResponseWithMissingFieldsIsAnEngineException() throws Exception {
        EngineClient client = engineScript("cat >/dev/null; echo '{\"damage\":1}'", 2000);
        assertThatThrownBy(() -> client.resolve(request))
                .isInstanceOf(EngineException.class).hasMessageContaining("missing required fields");
    }

    @Test
    void anEngineThatRefusesTheMoveIsAnEngineException() throws Exception {
        EngineClient client = engineScript("cat >/dev/null; echo '"
                + OK.replace("}", ",\"success\":false}") + "'", 2000);
        assertThatThrownBy(() -> client.resolve(request))
                .isInstanceOf(EngineException.class).hasMessageContaining("refused");
    }

    @Test
    void aMissingProgramIsAnEngineExceptionNotACrash() {
        EngineClient client = new ProcessEngineClient(
                new EngineProperties(dir.resolve("does-not-exist").toString(), 1000), new ObjectMapper());
        assertThatThrownBy(() -> client.resolve(request))
                .isInstanceOf(EngineException.class).hasMessageContaining("Could not start");
    }
}
