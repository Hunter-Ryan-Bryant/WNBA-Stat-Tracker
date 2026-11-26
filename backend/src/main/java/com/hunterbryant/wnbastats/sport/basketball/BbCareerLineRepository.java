package com.hunterbryant.wnbastats.sport.basketball;

import com.hunterbryant.wnbastats.season.SeasonType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

/** Read-only access to {@code v_bb_player_career}. */
interface BbCareerLineRepository extends Repository<BbPlayerCareerLine, String>,
        JpaSpecificationExecutor<BbPlayerCareerLine> {

    Optional<BbPlayerCareerLine> findByPlayerIdAndLeagueIdAndSeasonType(
            Long playerId, Long leagueId, SeasonType seasonType);
}
