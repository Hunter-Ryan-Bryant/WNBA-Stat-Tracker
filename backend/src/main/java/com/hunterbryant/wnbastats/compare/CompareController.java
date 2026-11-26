package com.hunterbryant.wnbastats.compare;

import com.hunterbryant.wnbastats.league.LeagueService;
import com.hunterbryant.wnbastats.season.SeasonType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/leagues/{league}/compare")
@Tag(name = "Compare")
class CompareController {

    private final LeagueService leagues;
    private final CompareService compare;

    CompareController(LeagueService leagues, CompareService compare) {
        this.leagues = leagues;
        this.compare = compare;
    }

    @GetMapping
    @Operation(summary = "Compare 2–4 players",
            description = "Each player's line for one season (or their career in this league) plus every season "
                    + "for trend charts.")
    CompareService.Comparison compare(
            @PathVariable String league,
            @Parameter(description = "2–4 player slugs, comma-separated") @RequestParam List<String> players,
            @Parameter(description = "Season label, or 'career'; defaults to the latest season")
            @RequestParam(required = false) String season,
            @RequestParam(required = false) SeasonType seasonType) {
        return compare.compare(leagues.require(league), players, season, seasonType);
    }
}
