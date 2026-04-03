package com.sabaa.quiz.controller;

import com.sabaa.quiz.dto.ApiDtos;
import com.sabaa.quiz.service.QuizService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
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

    @GetMapping("/{sessionId}/lobby")
    public ApiDtos.SessionLobbySnapshot lobby(@PathVariable String sessionId) {
        return quizService.getLobbySnapshot(sessionId);
    }

    @PatchMapping("/{sessionId}/preferences")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updatePreferencesPatch(
            @PathVariable String sessionId,
            @Valid @RequestBody ApiDtos.UpdateSessionPreferencesRequest request
    ) {
        quizService.updateSessionPreferences(sessionId, request);
    }

    /** Même logique que PATCH — POST est autorisé par CORS partout (PATCH manquait avant). */
    @PostMapping("/{sessionId}/preferences")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updatePreferencesPost(
            @PathVariable String sessionId,
            @Valid @RequestBody ApiDtos.UpdateSessionPreferencesRequest request
    ) {
        quizService.updateSessionPreferences(sessionId, request);
    }
}
