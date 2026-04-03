package com.sabaa.quiz.malekgpt;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MalekGptConfig {

    @Bean(name = "malekEmbeddingStore")
    InMemoryEmbeddingStore<TextSegment> malekEmbeddingStore() {
        return new InMemoryEmbeddingStore<>();
    }

    @Bean(name = "malekEmbeddingModel")
    EmbeddingModel malekEmbeddingModel(
            MalekGptProperties properties,
            @Value("${spring.ai.openai.api-key:}") String apiKey
    ) {
        return OpenAiEmbeddingModel.builder()
                .apiKey(apiKey == null ? "" : apiKey.trim())
                .modelName(properties.getEmbeddingModel())
                .maxSegmentsPerBatch(properties.getEmbeddingMaxSegmentsPerBatch())
                .build();
    }

    @Bean(name = "malekChatModel")
    ChatModel malekChatModel(
            MalekGptProperties properties,
            @Value("${spring.ai.openai.api-key:}") String apiKey
    ) {
        return OpenAiChatModel.builder()
                .apiKey(apiKey == null ? "" : apiKey.trim())
                .modelName(properties.getChatModel())
                .temperature(properties.getChatTemperature())
                .build();
    }
}
