package com.twiggy;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;
import org.springframework.context.annotation.Bean;

/** Starts the whole app. We have our own tokens, so Spring's ready-made "user" with a generated password stays off. */
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class TwiggyApplication {

    public static void main(String[] args) {
        SpringApplication.run(TwiggyApplication.class, args);
    }

    /** Classes ask this clock for the time, so that a test can move it. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
