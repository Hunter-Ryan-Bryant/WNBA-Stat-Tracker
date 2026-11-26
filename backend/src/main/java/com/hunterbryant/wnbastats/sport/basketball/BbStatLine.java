package com.hunterbryant.wnbastats.sport.basketball;

import com.hunterbryant.wnbastats.sport.SportStats;
import java.math.BigDecimal;

/** Basketball box-score totals for one stint, as parsed from an import row. */
record BbStatLine(
        BigDecimal minutes,
        int points,
        int oreb,
        int dreb,
        int ast,
        int stl,
        int blk,
        int tov,
        int pf,
        int fgm,
        int fga,
        int fg3m,
        int fg3a,
        int ftm,
        int fta) implements SportStats {

    int computedPoints() {
        return 2 * fgm + fg3m + ftm;
    }
}
