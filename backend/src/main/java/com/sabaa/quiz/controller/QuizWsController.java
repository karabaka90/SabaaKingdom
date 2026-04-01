package com.sabaa.quiz.controller;

import com.sabaa.quiz.dto.ApiDtos;
import com.sabaa.quiz.service.QuizService;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.stereotype.Controller;

@Controller
public class QuizWsController {

    private final QuizService quizService;

    public QuizWsController(QuizService quizService) {
        this.quizService = quizService;
    }

    @MessageMapping("/session.next")
    public void next(ApiDtos.NextQuestionCommand command) {
        quizService.nextQuestion(command);
    }

    @MessageMapping("/session.answer")
    public void answer(ApiDtos.SubmitAnswerCommand command) {
        quizService.submitAnswer(command);
    }

    @MessageMapping("/session.reveal")
    public void reveal(ApiDtos.NextQuestionCommand command) {
        quizService.revealCurrentQuestion(command.getSessionId(), command.getHostId());
    }

    @MessageMapping("/session.remove-player")
    public void removePlayer(ApiDtos.RemovePlayerCommand command) {
        quizService.removePlayer(command.getSessionId(), command.getHostId(), command.getPlayerId());
    }
}
