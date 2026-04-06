package com.sabaa.quiz;

import com.sabaa.quiz.auth.config.AuthProperties;
import com.sabaa.quiz.config.DashboardAuthProperties;
import com.sabaa.quiz.config.QuestionBankProperties;
import com.sabaa.quiz.malekgpt.MalekGptProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties({QuestionBankProperties.class, MalekGptProperties.class, DashboardAuthProperties.class, AuthProperties.class})
public class SabaaQuizApplication {

    public static void main(String[] args) {
        SpringApplication.run(SabaaQuizApplication.class, args);
    }
}
