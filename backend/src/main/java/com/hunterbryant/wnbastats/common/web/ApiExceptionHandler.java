package com.hunterbryant.wnbastats.common.web;

import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Renders API errors as RFC 9457 {@code application/problem+json}. Spring MVC's own exceptions
 * (bad params, unsupported methods, ...) are handled by the superclass; application exceptions
 * are mapped here. Stack traces are never exposed.
 */
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    /** Problem types are relative URI references (RFC 9457 §3.1.1), resolved against the API host. */
    static final String TYPE_BASE = "/problems/";

    @ExceptionHandler(NotFoundException.class)
    ProblemDetail handleNotFound(NotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setType(URI.create(TYPE_BASE + "not-found"));
        problem.setTitle("Resource not found");
        problem.setProperty("resource", ex.getResource());
        problem.setProperty("key", ex.getKey());
        return problem;
    }
}
