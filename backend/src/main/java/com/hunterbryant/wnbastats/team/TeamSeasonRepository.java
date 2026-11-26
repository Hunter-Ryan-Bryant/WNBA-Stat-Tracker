package com.hunterbryant.wnbastats.team;

import com.hunterbryant.wnbastats.season.Season;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamSeasonRepository extends JpaRepository<TeamSeason, Long> {

    Optional<TeamSeason> findByTeamAndSeason(Team team, Season season);

    List<TeamSeason> findBySeason(Season season);
}
