package com.hunterbryant.wnbastats.team;

import com.hunterbryant.wnbastats.common.persistence.BaseEntity;
import com.hunterbryant.wnbastats.season.SeasonType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.Objects;

/**
 * A team's record for one season type. {@code ties} is nullable because most basketball leagues
 * have none, while other sports (draws in soccer) do. Standings order and derived columns
 * (win %, games behind, points) are computed by the league's sport module.
 */
@Entity
@Table(name = "team_season_record")
public class TeamSeasonRecord extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_season_id", nullable = false, updatable = false)
    private TeamSeason teamSeason;

    @Enumerated(EnumType.STRING)
    @Column(name = "season_type", nullable = false, updatable = false)
    private SeasonType seasonType;

    @Column(nullable = false)
    private int wins;

    @Column(nullable = false)
    private int losses;

    private Integer ties;

    protected TeamSeasonRecord() {
    }

    public TeamSeasonRecord(TeamSeason teamSeason, SeasonType seasonType, int wins, int losses, Integer ties) {
        this.teamSeason = Objects.requireNonNull(teamSeason, "teamSeason");
        this.seasonType = Objects.requireNonNull(seasonType, "seasonType");
        updateRecord(wins, losses, ties);
    }

    public void updateRecord(int wins, int losses, Integer ties) {
        if (wins < 0 || losses < 0 || (ties != null && ties < 0)) {
            throw new IllegalArgumentException("Record values must be non-negative");
        }
        this.wins = wins;
        this.losses = losses;
        this.ties = ties;
    }

    public TeamSeason getTeamSeason() {
        return teamSeason;
    }

    public SeasonType getSeasonType() {
        return seasonType;
    }

    public int getWins() {
        return wins;
    }

    public int getLosses() {
        return losses;
    }

    public Integer getTies() {
        return ties;
    }

    public int getGamesPlayed() {
        return wins + losses + (ties == null ? 0 : ties);
    }
}
