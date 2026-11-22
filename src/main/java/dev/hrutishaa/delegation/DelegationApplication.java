package dev.hrutishaa.delegation;

import dev.hrutishaa.delegation.config.DelegationProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(DelegationProperties.class)
public class DelegationApplication {

    public static void main(String[] args) {
        SpringApplication.run(DelegationApplication.class, args);
    }
}
