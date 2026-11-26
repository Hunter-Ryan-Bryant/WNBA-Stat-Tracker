package com.hunterbryant.wnbastats.league;

import com.hunterbryant.wnbastats.common.web.NotFoundException;
import com.hunterbryant.wnbastats.sport.SportRegistry;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class LeagueService {

    private final LeagueRepository leagues;
    private final SportRegistry sports;

    LeagueService(LeagueRepository leagues, SportRegistry sports) {
        this.leagues = leagues;
        this.sports = sports;
    }

    /** The league with this code and its sport module, or 404. */
    public LeagueContext require(String code) {
        League league = leagues.findByCode(code).orElseThrow(() -> new NotFoundException("league", code));
        return new LeagueContext(league, sports.require(league.getSport()));
    }

    /** All leagues, default first, then by name. */
    public List<League> all() {
        return leagues.findAllByOrderByNameAsc().stream()
                .sorted(Comparator.comparing(League::isDefaultLeague).reversed())
                .toList();
    }
}
