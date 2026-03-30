package com.sabaa.quiz.controller;

import com.sabaa.quiz.dto.ApiDtos;
import com.sabaa.quiz.service.QuizService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sessions")
public class SessionController {

    private final QuizService quizService;

    public SessionController(QuizService quizService) {
        this.quizService = quizService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiDtos.SessionJoinResponse create(@Valid @RequestBody ApiDtos.CreateSessionRequest request) {
        return quizService.createSession(request);
    }

    @PostMapping("/{sessionId}/join")
    public ApiDtos.SessionJoinResponse join(
            @PathVariable String sessionId,
            @Valid @RequestBody ApiDtos.JoinSessionRequest request
    ) {
        return quizService.joinSession(sessionId, request);
    }
}
