package com.hunterbryant.wnbastats.sport;

import java.util.List;
import java.util.Set;

/**
 * Extension point for a sport. The core (leagues, seasons, teams, players, stints, importer and
 * API shell) is sport-agnostic; everything that depends on what a sport measures is provided by
 * an implementation of this interface, registered as a Spring bean.
 *
 * <p>Adding a sport means adding a module under {@code sport/<name>/} plus migrations for its stat
 * tables and views; no core code changes. The interface grows as features land: stat-row
 * parsing (importer), stat-line queries (leaderboards) and standings calculation (read API).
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
}
