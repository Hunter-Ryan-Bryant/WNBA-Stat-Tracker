package com.hunterbryant.wnbastats.standings;

import com.hunterbryant.wnbastats.league.LeagueService;
import com.hunterbryant.wnbastats.season.SeasonType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/leagues/{league}/standings")
@Tag(name = "Standings")
class StandingsController {

    private final LeagueService leagues;
    private final StandingsService standings;

    StandingsController(LeagueService leagues, StandingsService standings) {
        this.leagues = leagues;
        this.standings = standings;
    }

    @GetMapping
    @Operation(summary = "League standings",
            description = "Grouped by conference. Columns (e.g. W, L, PCT, GB) are defined by the league's sport.")
    StandingsService.Standings standings(@PathVariable String league,
                                         @RequestParam(required = false) String season,
                                         @RequestParam(required = false) SeasonType seasonType) {
        return standings.standings(leagues.require(league), season, seasonType);
    }
}
