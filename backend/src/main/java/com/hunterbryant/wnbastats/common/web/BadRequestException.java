package com.hunterbryant.wnbastats.common.web;

/** A request parameter is well-formed but not acceptable. Rendered as HTTP 400. */
public class BadRequestException extends RuntimeException {

    private final String parameter;

    public BadRequestException(String parameter, String message) {
        super(message);
        this.parameter = parameter;
    }

    public String getParameter() {
        return parameter;
    }
}
