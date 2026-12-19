package com.synergy.bookshop.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

@Configuration
@EnableScheduling
public class AppConfig {

    /**
     * Единый источник времени для сервисов: упрощает тестирование сроков аренды
     * и позволяет подменить часы без изменения бизнес-логики.
     */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
