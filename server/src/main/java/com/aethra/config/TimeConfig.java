package com.aethra.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Provides the clock used for "today" (daily quest) and completion times. Always UTC; tests can replace it. */
@Configuration
public class TimeConfig {
    @Bean
    public Clock clock() { return Clock.systemUTC(); }
}
