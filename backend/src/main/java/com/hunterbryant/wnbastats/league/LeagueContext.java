package com.hunterbryant.wnbastats.league;

import com.hunterbryant.wnbastats.sport.SportModule;

/** A league resolved from a request, with the sport module that owns its stats. */
public record LeagueContext(League league, SportModule sport) {

    public long leagueId() {
        return league.getId();
    }

    public String code() {
        return league.getCode();
    }
}
