package com.hunterbryant.wnbastats.sport;

/** A team's record, as handed to a sport module for ranking. */
public record TeamRecordRow(String team, int wins, int losses, Integer ties) {
}
