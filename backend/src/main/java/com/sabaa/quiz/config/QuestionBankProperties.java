package com.sabaa.quiz.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "app.question-bank")
public class QuestionBankProperties {
    /** Si true et clé non vide : GET /api/v1/question-bank/questions avec en-tête X-API-Key. */
    private boolean readApiEnabled;
    private String readApiKey;
}
