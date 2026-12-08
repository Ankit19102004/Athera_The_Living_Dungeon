package com.aethra;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/** Entry point of the Aethra game server. */
@SpringBootApplication
@ConfigurationPropertiesScan   // picks up EngineProperties (engine.path / engine.timeout-ms)
public class AethraApplication {
    public static void main(String[] args) {
        SpringApplication.run(AethraApplication.class, args);
    }
}
