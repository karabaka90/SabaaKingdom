package com.sabaa.quiz.malekgpt.dto;

import java.util.List;

public record AskResponse(
        String answer,
        List<String> sources
) {}
