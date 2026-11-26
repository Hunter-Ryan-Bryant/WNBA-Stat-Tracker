package com.hunterbryant.wnbastats.team;

import com.hunterbryant.wnbastats.season.Season;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface TeamSeasonRepository extends JpaRepository<TeamSeason, Long> {

    Optional<TeamSeason> findByTeamAndSeason(Team team, Season season);

    List<TeamSeason> findBySeason(Season season);

    /**
     * Removes a season's team entries for teams no longer listed in its data (their records go
     * with them through {@code ON DELETE CASCADE}). Callers must delete the season's stints first.
     */
    @Modifying
    @Query("delete from TeamSeason ts where ts.season = :season and ts.team not in :keep")
    int deleteBySeasonAndTeamNotIn(Season season, Collection<Team> keep);
}
