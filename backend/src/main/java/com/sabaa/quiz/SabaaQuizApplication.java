package com.sabaa.quiz;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SabaaQuizApplication {

    public static void main(String[] args) {
        SpringApplication.run(SabaaQuizApplication.class, args);
    }
}
