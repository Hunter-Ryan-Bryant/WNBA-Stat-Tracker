package com.hunterbryant.wnbastats.league;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeagueRepository extends JpaRepository<League, Long> {

    Optional<League> findByCode(String code);

    Optional<League> findByDefaultLeagueTrue();

    List<League> findAllByOrderByNameAsc();
}
