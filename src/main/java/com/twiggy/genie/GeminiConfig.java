package com.twiggy.genie;

import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.HttpRetryOptions;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * Our own connection to Gemini. Left alone, Google's library quietly repeats a "quota used up" answer five times, which is
 * 15 seconds of silence. We try once and go to the next model instead.
 */
@Configuration(proxyBeanMethods = false)
class GeminiConfig {

    @Bean
    static Client googleGenAiClient(Environment env) {
        String key = env.getProperty("spring.ai.google.genai.api-key", "");
        return Client.builder()
                .apiKey(key.isBlank() ? "missing" : key)        // without a key the shop still opens; only Genie is "busy"
                .httpOptions(HttpOptions.builder()
                        .timeout(30_000)
                        .retryOptions(HttpRetryOptions.builder().attempts(1).build())
                        .build())
                .build();
    }
}
