package com.hunterbryant.wnbastats.team;

import com.hunterbryant.wnbastats.season.SeasonType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamSeasonRecordRepository extends JpaRepository<TeamSeasonRecord, Long> {

    Optional<TeamSeasonRecord> findByTeamSeasonAndSeasonType(TeamSeason teamSeason, SeasonType seasonType);
}
