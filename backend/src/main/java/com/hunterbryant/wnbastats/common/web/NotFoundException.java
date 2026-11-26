package com.hunterbryant.wnbastats.common.web;

/** A requested resource (league, team, player, ...) does not exist. Rendered as HTTP 404. */
public class NotFoundException extends RuntimeException {

    private final String resource;
    private final String key;

    public NotFoundException(String resource, String key) {
        super(capitalize(resource) + " '" + key + "' was not found");
        this.resource = resource;
        this.key = key;
    }

    public String getResource() {
        return resource;
    }

    public String getKey() {
        return key;
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
