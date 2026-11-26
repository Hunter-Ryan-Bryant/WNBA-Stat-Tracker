package com.hunterbryant.wnbastats.sport;

import java.util.List;

/** A player's season line plus the per-team stints it sums (one stint unless traded). */
public record PlayerSeasonLines(StatLineView season, List<StatLineView> stints) {

    public PlayerSeasonLines {
        stints = List.copyOf(stints);
    }
}
