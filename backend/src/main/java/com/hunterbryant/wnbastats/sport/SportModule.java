package com.hunterbryant.wnbastats.sport;

import com.hunterbryant.wnbastats.common.csv.CsvRow;
import com.hunterbryant.wnbastats.stint.PlayerStint;
import java.util.List;
import java.util.Set;

/**
 * Extension point for a sport. The core (leagues, seasons, teams, players, stints, importer and
 * API shell) is sport-agnostic; everything that depends on what a sport measures is provided by
 * an implementation of this interface, registered as a Spring bean.
 *
 * <p>Adding a sport means adding a module under {@code sport/<name>/} plus migrations for its stat
 * tables and views; no core code changes. The interface grows as features land: stat-line
 * queries (leaderboards) and standings calculation arrive with the read API.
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
}
