package com.hunterbryant.wnbastats.league;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConferenceRepository extends JpaRepository<Conference, Long> {

    Optional<Conference> findByLeagueAndCode(League league, String code);

    List<Conference> findByLeagueOrderByCodeAsc(League league);
}
