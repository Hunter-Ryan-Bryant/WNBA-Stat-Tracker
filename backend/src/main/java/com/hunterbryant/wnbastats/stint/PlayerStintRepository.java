package com.hunterbryant.wnbastats.stint;

import com.hunterbryant.wnbastats.player.Player;
import com.hunterbryant.wnbastats.team.TeamSeason;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlayerStintRepository extends JpaRepository<PlayerStint, Long> {

    List<PlayerStint> findByPlayer(Player player);

    List<PlayerStint> findByTeamSeason(TeamSeason teamSeason);
}
