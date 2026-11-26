package com.hunterbryant.wnbastats.sport;

/** Thrown when a league references a sport that has no registered {@link SportModule}. */
public class UnknownSportException extends RuntimeException {

    private final String sportCode;

    public UnknownSportException(String sportCode) {
        super("No sport module registered for sport '" + sportCode + "'");
        this.sportCode = sportCode;
    }

    public String getSportCode() {
        return sportCode;
    }
}
