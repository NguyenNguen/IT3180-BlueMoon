package com.bluemoon.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class StatisticTimeConfig {

    @Bean
    Clock statisticClock() {
        return Clock.systemDefaultZone();
    }
}
