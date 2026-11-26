package com.hunterbryant.wnbastats.common.web;

import com.hunterbryant.wnbastats.sport.InvalidStatQueryException;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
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

    @ExceptionHandler(BadRequestException.class)
    ProblemDetail handleBadRequest(BadRequestException ex) {
        return badRequest(ex.getParameter(), ex.getMessage());
    }

    @ExceptionHandler(InvalidStatQueryException.class)
    ProblemDetail handleInvalidStatQuery(InvalidStatQueryException ex) {
        return badRequest(ex.getParameter(), ex.getMessage());
    }

    /** Constraint violations on {@code @RequestParam}s (e.g. {@code size > 100}), listed per parameter. */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<Map<String, String>> errors = ex.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream().map(error -> Map.of(
                        "parameter", String.valueOf(result.getMethodParameter().getParameterName()),
                        "message", messageOf(error))))
                .toList();
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Invalid request parameters");
        problem.setType(URI.create(TYPE_BASE + "invalid-parameters"));
        problem.setTitle("Bad request");
        problem.setProperty("errors", errors);
        return handleExceptionInternal(ex, problem, headers, HttpStatus.BAD_REQUEST, request);
    }

    /** Unconvertible parameter values (e.g. {@code seasonType=BANANA}), with the accepted values for enums. */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String parameter = ex instanceof MethodArgumentTypeMismatchException m ? m.getName() : ex.getPropertyName();
        Class<?> type = ex.getRequiredType();
        String message = type != null && type.isEnum()
                ? "must be one of " + Arrays.toString(type.getEnumConstants()) + ", got '" + ex.getValue() + "'"
                : "has an invalid value '" + ex.getValue() + "'";
        ProblemDetail problem = badRequest(String.valueOf(parameter), parameter + " " + message);
        return handleExceptionInternal(ex, problem, headers, HttpStatus.BAD_REQUEST, request);
    }

    private static ProblemDetail badRequest(String parameter, String message) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, message);
        problem.setType(URI.create(TYPE_BASE + "invalid-parameters"));
        problem.setTitle("Bad request");
        problem.setProperty("errors", List.of(Map.of("parameter", parameter, "message", message)));
        return problem;
    }

    private static String messageOf(MessageSourceResolvable error) {
        return error.getDefaultMessage() == null ? "is invalid" : error.getDefaultMessage();
    }
}
