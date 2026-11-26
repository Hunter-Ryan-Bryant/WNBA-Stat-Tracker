package com.hunterbryant.wnbastats.importer;

import com.hunterbryant.wnbastats.league.League;
import com.hunterbryant.wnbastats.season.Season;
import com.hunterbryant.wnbastats.season.SeasonType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface ImportRunRepository extends JpaRepository<ImportRun, Long> {

    Optional<ImportRun> findFirstByLeagueAndSeasonAndSeasonTypeOrderByImportedAtDescIdDesc(
            League league, Season season, SeasonType seasonType);

    long countByLeagueAndSeason(League league, Season season);
}
