package com.sabaa.quiz.tassbi7.controller;

import com.sabaa.quiz.tassbi7.Tassbi7Exception;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/**
 * Erreurs neutres et limitées aux contrôleurs TASSBI7 (n'altère pas le handler global existant).
 * Rien n'est journalisé ni renvoyé : ni corps de requête, ni compteurs, ni token d'invitation.
 */
@RestControllerAdvice(assignableTypes = Tassbi7Controller.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class Tassbi7ExceptionHandler {

    @ExceptionHandler(Tassbi7Exception.class)
    public ResponseEntity<Map<String, String>> business(Tassbi7Exception ex) {
        return ResponseEntity.status(ex.getStatus()).body(Map.of("code", ex.getCode()));
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, HttpMessageNotReadableException.class})
    public ResponseEntity<Map<String, String>> invalid(Exception ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("code", "INVALID_REQUEST"));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> conflict(DataIntegrityViolationException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("code", "CONFLICT"));
    }
}
