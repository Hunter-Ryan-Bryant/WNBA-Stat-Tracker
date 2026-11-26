package com.hunterbryant.wnbastats.sport;

/** A stat request names an unknown stat or an unsupported combination. Rendered as HTTP 400. */
public class InvalidStatQueryException extends RuntimeException {

    private final String parameter;

    public InvalidStatQueryException(String parameter, String message) {
        super(message);
        this.parameter = parameter;
    }

    public String getParameter() {
        return parameter;
    }
}
