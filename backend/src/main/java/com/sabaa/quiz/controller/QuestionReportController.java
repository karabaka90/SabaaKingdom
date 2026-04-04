package com.sabaa.quiz.controller;

import com.sabaa.quiz.dto.ApiDtos;
import com.sabaa.quiz.service.QuestionReportService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Signalements sur une question de la banque ({@code generated_questions}) par des connaisseurs ou joueurs.
 */
@RestController
@RequestMapping("/api/generated-questions")
public class QuestionReportController {

    private final QuestionReportService questionReportService;

    public QuestionReportController(QuestionReportService questionReportService) {
        this.questionReportService = questionReportService;
    }

    @PostMapping("/{questionId}/reports")
    public ApiDtos.QuestionReportView submit(
            @PathVariable("questionId") Long questionId,
            @Valid @RequestBody ApiDtos.SubmitQuestionReportRequest request
    ) {
        return questionReportService.submit(questionId, request);
    }
}
