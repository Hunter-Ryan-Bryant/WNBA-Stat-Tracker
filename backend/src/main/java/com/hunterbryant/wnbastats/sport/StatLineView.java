package com.hunterbryant.wnbastats.sport;

import java.util.List;
import java.util.Map;

/**
 * One stat line in sport-neutral form: who, when, for whom, and a map of stat key to value
 * (keys and formats described by {@link SportModule#statFields()}). Values are already rounded
 * for display; a value is {@code null} when undefined (e.g. 3P% with no attempts).
 *
 * @param season        season label, or null for a career line
 * @param teams         team abbreviations in stint order (several for a traded player)
 * @param seasonsPlayed number of seasons summed (career lines only), else null
 */
public record StatLineView(
        String playerSlug,
        String playerName,
        String season,
        List<String> teams,
        String position,
        Integer seasonsPlayed,
        Map<String, Number> stats) {

    public StatLineView {
        teams = List.copyOf(teams);
    }
}
