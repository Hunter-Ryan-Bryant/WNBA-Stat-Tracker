package com.hunterbryant.wnbastats.sport;

import com.hunterbryant.wnbastats.season.SeasonType;
import java.util.Objects;

/**
 * A leaderboard / stats-table request, already resolved by the core (league and season exist,
 * season type is supported). The sport module validates the stat-specific parts (sort key).
 *
 * @param seasonId  season to query; ignored for {@link StatScope#CAREER}
 * @param team      team abbreviation: restricts to that team's stints (season scope only)
 * @param position  position code filter, or null
 * @param qualified apply the sport's minimum-games/attempts rules for the sort stat
 * @param minGames  explicit minimum games played (replaces the games part of the qualifier)
 * @param sort      stat key to sort by
 * @param ascending sort direction
 * @param page      zero-based page number
 * @param size      page size
 */
public record StatQuery(
        long leagueId,
        Long seasonId,
        SeasonType seasonType,
        StatScope scope,
        String team,
        String position,
        boolean qualified,
        Integer minGames,
        String sort,
        boolean ascending,
        int page,
        int size) {

    public StatQuery {
        Objects.requireNonNull(seasonType, "seasonType");
        Objects.requireNonNull(scope, "scope");
        Objects.requireNonNull(sort, "sort");
        if (scope == StatScope.SEASON && seasonId == null) {
            throw new IllegalArgumentException("A season-scoped query needs a season");
        }
    }
}
