package com.hunterbryant.wnbastats.team;

import com.hunterbryant.wnbastats.common.persistence.BaseEntity;
import com.hunterbryant.wnbastats.league.Conference;
import com.hunterbryant.wnbastats.season.Season;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * A team's participation in one season. Conference membership lives here (not on {@link Team})
 * because leagues realign; win/loss records live in {@link TeamSeasonRecord} per season type.
 */
@Entity
@Table(name = "team_season")
public class TeamSeason extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_id", nullable = false, updatable = false)
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "season_id", nullable = false, updatable = false)
    private Season season;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "conference_id")
    private Conference conference;

    protected TeamSeason() {
    }

    public TeamSeason(Team team, Season season, Conference conference) {
        this.team = Objects.requireNonNull(team, "team");
        this.season = Objects.requireNonNull(season, "season");
        this.conference = conference;
    }

    public void assignConference(Conference conference) {
        this.conference = conference;
    }

    public Team getTeam() {
        return team;
    }

    public Season getSeason() {
        return season;
    }

    public Conference getConference() {
        return conference;
    }
}
