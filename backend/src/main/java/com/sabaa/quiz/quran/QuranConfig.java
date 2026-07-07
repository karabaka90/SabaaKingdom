package com.sabaa.quiz.quran;

import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.time.Duration;
import java.util.concurrent.Executor;

@Configuration
public class QuranConfig {

    @Bean
    @ConditionalOnProperty(name = "app.quran.enabled", havingValue = "true", matchIfMissing = true)
    public OpenAIClient quranOpenAiClient(
            @Value("${spring.ai.openai.api-key}") String apiKey,
            QuranProperties properties
    ) {
        return OpenAIOkHttpClient.builder()
                .apiKey(apiKey)
                .timeout(Duration.ofSeconds(properties.getTimeoutSeconds()))
                .build();
    }

    @Bean(name = "quranTaskExecutor")
    public Executor quranTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("quran-");
        executor.initialize();
        return executor;
    }
}
