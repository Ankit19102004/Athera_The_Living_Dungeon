package com.aethra.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Test configuration that replaces the real C++ engine client with a scripted FakeEngineClient. */
@TestConfiguration
public class FakeEngineConfig {
    @Bean
    @Primary
    public FakeEngineClient fakeEngine() { return new FakeEngineClient(); }
}
