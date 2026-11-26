package com.hunterbryant.wnbastats.sport;

import com.hunterbryant.wnbastats.common.csv.CsvRow;
import com.hunterbryant.wnbastats.season.SeasonType;
import com.hunterbryant.wnbastats.stint.PlayerStint;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Extension point for a sport. The core (leagues, seasons, teams, players, stints, importer and
 * API) is sport-agnostic; everything that depends on what a sport measures is provided by an
 * implementation of this interface, registered as a Spring bean.
 *
 * <p>Adding a sport means adding a module under {@code sport/<name>/} plus migrations for its stat
 * tables and views; no core code changes. Stat values cross this boundary only as
 * {@code Map<String, Number>} keyed by {@link #statFields()}, so the API and UI render any sport.
 */
public interface SportModule {

    /** Identifier stored in {@code league.sport}, e.g. {@code basketball}. Lower snake case. */
    String sportCode();

    /** Human-readable sport name, e.g. "Basketball". */
    String displayName();

    /** Valid position codes for stints in this sport, e.g. {@code G}, {@code F}, {@code C}. */
    Set<String> positions();

    /** Every stat this sport exposes, in default display order. */
    List<StatFieldDescriptor> statFields();

    // ---- Import -----------------------------------------------------------------------------

    /** Sport-specific columns required in {@code player_stats.csv}, after the core columns. */
    List<String> statColumns();

    /**
     * Reads and validates this sport's stat columns from one {@code player_stats.csv} row. Problems
     * are recorded on the row; the returned value is only persisted if the whole file is valid.
     *
     * @param games games played in the stint (already parsed by the core), for cross-checks
     */
    SportStats parseStats(CsvRow row, int games);

    /** Persists stats previously returned by {@link #parseStats} for a newly saved stint. */
    void saveStats(PlayerStint stint, SportStats stats);

    // ---- Read side ----------------------------------------------------------------------------

    /** Stat key leaderboards sort by when the request names none, e.g. {@code ppg}. */
    String defaultSortKey();

    /** Stat keys featured as "league leaders" cards, e.g. points, rebounds, assists per game. */
    List<String> leaderStatKeys();

    /**
     * Ranked, paginated stat lines.
     *
     * @throws InvalidStatQueryException for an unknown sort key or unsupported combination
     */
    StatLinePage queryStatLines(StatQuery query);

    /** A player's season lines in one league, oldest first, each with its stints. */
    List<PlayerSeasonLines> playerSeasons(long playerId, long leagueId, SeasonType seasonType);

    /** A player's career line in one league, if they have any stats there. */
    Optional<StatLineView> playerCareer(long playerId, long leagueId, SeasonType seasonType);

    /** Columns a standings table shows, e.g. wins, losses, win %, games behind. */
    List<StatFieldDescriptor> standingsColumns();

    /** Orders one standings group (a conference, or the whole league) and computes its columns. */
    List<StandingRow> rankStandings(List<TeamRecordRow> teams);
}
