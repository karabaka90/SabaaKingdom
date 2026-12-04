package com.sabaa.quiz.tassbi7;

import org.springframework.http.HttpStatus;

/** Erreur métier TASSBI7 : message neutre, jamais de donnée sensible (token, pratique religieuse). */
public class Tassbi7Exception extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public Tassbi7Exception(HttpStatus status, String code) {
        super(code);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public static Tassbi7Exception notFound() {
        return new Tassbi7Exception(HttpStatus.NOT_FOUND, "NOT_FOUND");
    }

    public static Tassbi7Exception badRequest(String code) {
        return new Tassbi7Exception(HttpStatus.BAD_REQUEST, code);
    }
}
