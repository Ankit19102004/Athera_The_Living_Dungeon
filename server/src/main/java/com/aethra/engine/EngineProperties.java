package com.aethra.engine;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Settings from application.yml: `engine.path` and `engine.timeout-ms` (default 2000). */
@ConfigurationProperties(prefix = "engine")
public record EngineProperties(String path, @DefaultValue("2000") long timeoutMs) {
}
