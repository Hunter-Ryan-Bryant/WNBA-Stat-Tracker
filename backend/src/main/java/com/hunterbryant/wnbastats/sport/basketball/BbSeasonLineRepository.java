package com.hunterbryant.wnbastats.sport.basketball;

import com.hunterbryant.wnbastats.season.SeasonType;
import java.util.List;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

/** Read-only access to {@code v_bb_player_season}. */
interface BbSeasonLineRepository extends Repository<BbPlayerSeasonLine, String>,
        JpaSpecificationExecutor<BbPlayerSeasonLine> {

    List<BbPlayerSeasonLine> findByPlayerIdAndLeagueIdAndSeasonTypeOrderByStartYearAsc(
            Long playerId, Long leagueId, SeasonType seasonType);
}
