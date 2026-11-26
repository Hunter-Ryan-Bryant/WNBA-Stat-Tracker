package com.hunterbryant.wnbastats.season;

import com.hunterbryant.wnbastats.common.persistence.BaseEntity;
import com.hunterbryant.wnbastats.league.League;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * One season of a league. {@code label} is the public identifier ("2025", or "2025-26" for
 * sports whose seasons span two calendar years); {@code startYear} provides ordering.
 */
@Entity
@Table(name = "season")
public class Season extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "league_id", nullable = false, updatable = false)
    private League league;

    @Column(nullable = false, updatable = false)
    private String label;

    @Column(name = "start_year", nullable = false)
    private int startYear;

    @Column(name = "games_scheduled_regular")
    private Integer gamesScheduledRegular;

    protected Season() {
    }

    public Season(League league, String label, int startYear) {
        this.league = Objects.requireNonNull(league, "league");
        this.label = Objects.requireNonNull(label, "label");
        this.startYear = startYear;
    }

    public void updateDetails(int startYear, Integer gamesScheduledRegular) {
        this.startYear = startYear;
        this.gamesScheduledRegular = gamesScheduledRegular;
    }

    public League getLeague() {
        return league;
    }

    public String getLabel() {
        return label;
    }

    public int getStartYear() {
        return startYear;
    }

    public Integer getGamesScheduledRegular() {
        return gamesScheduledRegular;
    }
}
