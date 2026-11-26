package com.hunterbryant.wnbastats.sport.basketball;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

/** One player's career in one league, seasons summed ({@code v_bb_player_career}). */
@Entity
@Immutable
@Table(name = "v_bb_player_career")
class BbPlayerCareerLine extends BbStatLineColumns {

    /** Synthetic key: player id, league id and season type. */
    @Id
    private String id;
    private Integer seasonsPlayed;
    private String firstSeason;
    private String lastSeason;

    @Override
    String seasonLabel() {
        return null;
    }

    @Override
    Integer seasonsPlayed() {
        return seasonsPlayed;
    }

    String getFirstSeason() { return firstSeason; }
    String getLastSeason() { return lastSeason; }
}
