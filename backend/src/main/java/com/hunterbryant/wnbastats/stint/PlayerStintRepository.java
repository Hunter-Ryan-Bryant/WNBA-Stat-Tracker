package com.hunterbryant.wnbastats.stint;

import com.hunterbryant.wnbastats.player.Player;
import com.hunterbryant.wnbastats.season.Season;
import com.hunterbryant.wnbastats.team.TeamSeason;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PlayerStintRepository extends JpaRepository<PlayerStint, Long> {

    List<PlayerStint> findByPlayer(Player player);

    List<PlayerStint> findByTeamSeason(TeamSeason teamSeason);

    /**
     * Removes every stint in a season (all season types). Sport stat rows go with them through
     * {@code ON DELETE CASCADE}. Used by the importer, which replaces a season atomically.
     */
    @Modifying
    @Query("delete from PlayerStint s where s.teamSeason.id in "
            + "(select ts.id from TeamSeason ts where ts.season = :season)")
    int deleteBySeason(Season season);
}
