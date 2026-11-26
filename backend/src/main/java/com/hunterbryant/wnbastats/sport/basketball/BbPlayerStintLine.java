package com.hunterbryant.wnbastats.sport.basketball;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** One stint with derived stats ({@code v_bb_player_stint}). */
@Entity
@Immutable
@Table(name = "v_bb_player_stint")
class BbPlayerStintLine extends BbStatLineColumns {

    @Id
    private Long id;
    private Long seasonId;
    private String seasonLabel;
    private Integer startYear;
    private String teamAbbr;
    private Integer stintOrder;

    @Override
    String seasonLabel() {
        return seasonLabel;
    }

    Long getId() { return id; }
    Long getSeasonId() { return seasonId; }
    Integer getStartYear() { return startYear; }
    String getTeamAbbr() { return teamAbbr; }
    Integer getStintOrder() { return stintOrder; }
}
