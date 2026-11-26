package com.hunterbryant.wnbastats.stint;

import com.hunterbryant.wnbastats.common.persistence.BaseEntity;
import com.hunterbryant.wnbastats.player.Player;
import com.hunterbryant.wnbastats.season.SeasonType;
import com.hunterbryant.wnbastats.team.TeamSeason;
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
 * One player's time with one team in one season (and season type). A player traded mid-season
 * has several stints; there is deliberately no stored season-total row, since totals are
 * aggregated in SQL views.
 *
 * <p>This entity holds only sport-agnostic facts. Each sport module stores its stat columns in
 * its own 1:1 table keyed by the stint id.
 */
@Entity
@Table(name = "player_stint")
public class PlayerStint extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id", nullable = false, updatable = false)
    private Player player;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "team_season_id", nullable = false, updatable = false)
    private TeamSeason teamSeason;

    @Enumerated(EnumType.STRING)
    @Column(name = "season_type", nullable = false, updatable = false)
    private SeasonType seasonType;

    @Column(name = "stint_order", nullable = false, updatable = false)
    private int stintOrder;

    /** Sport-specific position code, validated by the league's sport module. */
    private String position;

    @Column(nullable = false)
    private int games;

    @Column(name = "games_started")
    private Integer gamesStarted;

    protected PlayerStint() {
    }

    public PlayerStint(Player player, TeamSeason teamSeason, SeasonType seasonType, int stintOrder,
                       String position, int games, Integer gamesStarted) {
        if (stintOrder < 1) {
            throw new IllegalArgumentException("stintOrder must be >= 1");
        }
        if (games < 0 || (gamesStarted != null && (gamesStarted < 0 || gamesStarted > games))) {
            throw new IllegalArgumentException("games must be >= 0 and 0 <= gamesStarted <= games");
        }
        this.player = Objects.requireNonNull(player, "player");
        this.teamSeason = Objects.requireNonNull(teamSeason, "teamSeason");
        this.seasonType = Objects.requireNonNull(seasonType, "seasonType");
        this.stintOrder = stintOrder;
        this.position = position;
        this.games = games;
        this.gamesStarted = gamesStarted;
    }

    public Player getPlayer() {
        return player;
    }

    public TeamSeason getTeamSeason() {
        return teamSeason;
    }

    public SeasonType getSeasonType() {
        return seasonType;
    }

    public int getStintOrder() {
        return stintOrder;
    }

    public String getPosition() {
        return position;
    }

    public int getGames() {
        return games;
    }

    public Integer getGamesStarted() {
        return gamesStarted;
    }
}
