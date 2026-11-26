package com.hunterbryant.wnbastats.team;

import com.hunterbryant.wnbastats.season.Season;
import com.hunterbryant.wnbastats.season.SeasonType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface TeamSeasonRecordRepository extends JpaRepository<TeamSeasonRecord, Long> {

    Optional<TeamSeasonRecord> findByTeamSeasonAndSeasonType(TeamSeason teamSeason, SeasonType seasonType);

    /** Every team's record in a season, with team and conference loaded. */
    @Query("""
            select r from TeamSeasonRecord r
            join fetch r.teamSeason ts
            join fetch ts.team t
            left join fetch ts.conference
            where ts.season = :season and r.seasonType = :seasonType
            order by t.abbreviation""")
    List<TeamSeasonRecord> findSeasonRecords(Season season, SeasonType seasonType);

    /** One team's records across seasons, newest first, with season and conference loaded. */
    @Query("""
            select r from TeamSeasonRecord r
            join fetch r.teamSeason ts
            join fetch ts.season s
            left join fetch ts.conference
            where ts.team = :team and r.seasonType = :seasonType
            order by s.startYear desc""")
    List<TeamSeasonRecord> findTeamHistory(Team team, SeasonType seasonType);
}
