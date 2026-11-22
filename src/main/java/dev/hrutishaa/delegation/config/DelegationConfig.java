package dev.hrutishaa.delegation.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DelegationConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
