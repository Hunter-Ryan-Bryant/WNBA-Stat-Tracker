package com.hunterbryant.wnbastats.team;

import com.hunterbryant.wnbastats.league.League;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamRepository extends JpaRepository<Team, Long> {

    Optional<Team> findByLeagueAndAbbreviation(League league, String abbreviation);
}
