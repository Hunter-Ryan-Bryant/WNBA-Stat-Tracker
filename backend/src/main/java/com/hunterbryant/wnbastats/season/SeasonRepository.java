package com.hunterbryant.wnbastats.season;

import com.hunterbryant.wnbastats.league.League;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SeasonRepository extends JpaRepository<Season, Long> {

    Optional<Season> findByLeagueAndLabel(League league, String label);

    /** The league's most recent season, used as the default when a request omits {@code season}. */
    Optional<Season> findFirstByLeagueOrderByStartYearDesc(League league);

    List<Season> findByLeagueOrderByStartYearDesc(League league);
}
