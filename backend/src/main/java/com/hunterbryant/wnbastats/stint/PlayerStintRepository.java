package com.hunterbryant.wnbastats.stint;

import com.hunterbryant.wnbastats.league.League;
import com.hunterbryant.wnbastats.player.Player;
import com.hunterbryant.wnbastats.season.Season;
import com.hunterbryant.wnbastats.team.TeamSeason;
import java.util.Collection;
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

    /** Every league a player has appeared in: the default league first, then by name. */
    @Query("""
            select distinct l from PlayerStint s
            join s.teamSeason ts join ts.team t join t.league l
            where s.player = :player
            order by l.defaultLeague desc, l.name""")
    List<League> findLeaguesOf(Player player);

    /** (player id, league code) pairs for a page of players. */
    @Query("""
            select distinct s.player.id, l.code from PlayerStint s
            join s.teamSeason ts join ts.team t join t.league l
            where s.player.id in :playerIds""")
    List<Object[]> findLeagueCodesByPlayerIds(Collection<Long> playerIds);
}
