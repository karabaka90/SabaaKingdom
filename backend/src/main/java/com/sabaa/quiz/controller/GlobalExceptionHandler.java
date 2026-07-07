package com.sabaa.quiz.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.sabaa.quiz.malekgpt.MalekGptNotConfiguredException;
import com.sabaa.quiz.quran.QuranNotConfiguredException;

import java.util.stream.Collectors;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail handleIllegalArgument(IllegalArgumentException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(MalekGptNotConfiguredException.class)
    public ProblemDetail handleMalekGptNotConfigured(MalekGptNotConfiguredException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
    }

    @ExceptionHandler(QuranNotConfiguredException.class)
    public ProblemDetail handleQuranNotConfigured(QuranNotConfiguredException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
        String msg = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .collect(Collectors.joining("; "));
        if (msg.isBlank()) {
            msg = "Données invalides";
        }
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, msg);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail handleNotReadable(HttpMessageNotReadableException ex) {
        String root = ex.getMostSpecificCause() != null
                ? ex.getMostSpecificCause().getMessage()
                : ex.getMessage();
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                root == null || root.isBlank() ? "Corps JSON invalide ou incomplet" : root);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrity(DataIntegrityViolationException ex) {
        log.warn("Contrainte base : {}", ex.getMostSpecificCause() != null
                ? ex.getMostSpecificCause().getMessage()
                : ex.getMessage());
        String msg = "Cette donnée existe déjà ou est invalide (ex. e-mail déjà utilisé).";
        String low = String.valueOf(ex.getMostSpecificCause() != null
                ? ex.getMostSpecificCause().getMessage()
                : ex.getMessage()).toLowerCase();
        if (low.contains("email") || low.contains("unique")) {
            msg = "Un compte ou une inscription existe déjà avec cet e-mail.";
        }
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, msg);
    }

    @ExceptionHandler(TransactionSystemException.class)
    public ProblemDetail handleTransactionSystem(TransactionSystemException ex) {
        Throwable cause = ex.getMostSpecificCause();
        if (cause instanceof IllegalArgumentException iae) {
            return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, iae.getMessage());
        }
        log.error("Erreur transaction", ex);
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                cause != null && cause.getMessage() != null
                        ? cause.getMessage()
                        : "Erreur lors de l’enregistrement.");
    }
}
