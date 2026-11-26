package com.hunterbryant.wnbastats.sport.basketball;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** One player-season, stints summed ({@code v_bb_player_season}). */
@Entity
@Immutable
@Table(name = "v_bb_player_season")
class BbPlayerSeasonLine extends BbStatLineColumns {

    /** Synthetic key: player id, season id and season type. */
    @Id
    private String id;
    private Long seasonId;
    private String seasonLabel;
    private Integer startYear;

    @Override
    String seasonLabel() {
        return seasonLabel;
    }

    Long getSeasonId() { return seasonId; }
    Integer getStartYear() { return startYear; }
}
