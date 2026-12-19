package com.synergy.bookshop.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.LocalDateTime;

/**
 * Подменяет системные часы приложения управляемыми часами теста.
 */
@TestConfiguration
public class MutableClockConfig {

    public static final LocalDateTime DEFAULT_START = LocalDateTime.of(2026, 3, 10, 12, 0);

    @Bean
    @Primary
    public MutableClock mutableClock() {
        return MutableClock.at(DEFAULT_START);
    }
}
