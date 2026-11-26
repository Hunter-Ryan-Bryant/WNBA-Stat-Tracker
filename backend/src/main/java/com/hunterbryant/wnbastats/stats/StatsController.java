package com.hunterbryant.wnbastats.stats;

import com.hunterbryant.wnbastats.league.LeagueService;
import com.hunterbryant.wnbastats.season.SeasonType;
import com.hunterbryant.wnbastats.sport.StatScope;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/leagues/{league}/stats")
@Tag(name = "Stats", description = "Leaderboards, stat tables and stat metadata")
class StatsController {

    private final LeagueService leagues;
    private final StatsService stats;

    StatsController(LeagueService leagues, StatsService stats) {
        this.leagues = leagues;
        this.stats = stats;
    }

    @GetMapping("/players")
    @Operation(summary = "Ranked player stat lines",
            description = "Serves both leaderboards and the full stats table. Sorting, filtering and pagination "
                    + "happen in the database, including on derived stats like PPG or TS%.")
    StatsService.StatsPage players(
            @PathVariable String league,
            @Parameter(description = "Season label; defaults to the latest season") @RequestParam(required = false) String season,
            @RequestParam(required = false) SeasonType seasonType,
            @Parameter(description = "SEASON (default) or CAREER") @RequestParam(required = false) StatScope scope,
            @Parameter(description = "Team abbreviation: that team's stints only") @RequestParam(required = false) String team,
            @RequestParam(required = false) String position,
            @Parameter(description = "Apply minimum games/attempts rules for the sort stat")
            @RequestParam(defaultValue = "true") boolean qualified,
            @Parameter(description = "Minimum games played (overrides the games rule)")
            @RequestParam(required = false) @Min(0) Integer minGames,
            @Parameter(description = "Stat key to sort by; defaults to the sport's headline stat")
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "desc") @Pattern(regexp = "asc|desc", message = "must be 'asc' or 'desc'") String dir,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int size) {
        return stats.players(leagues.require(league), new StatsService.StatsRequest(season, seasonType, scope, team,
                position, qualified, minGames, sort, "asc".equals(dir), page, size));
    }

    @GetMapping("/leaders")
    @Operation(summary = "League leaders", description = "Top players for several stats at once (qualified).")
    StatsService.Leaders leaders(
            @PathVariable String league,
            @RequestParam(required = false) String season,
            @RequestParam(required = false) SeasonType seasonType,
            @Parameter(description = "Stat keys; defaults to the sport's featured stats")
            @RequestParam(required = false) List<String> stats,
            @RequestParam(defaultValue = "5") @Min(1) @Max(25) int limit) {
        return this.stats.leaders(leagues.require(league), season, seasonType, stats, limit);
    }

    @GetMapping("/fields")
    @Operation(summary = "Stat field metadata",
            description = "Keys, labels, formats and grouping for every stat this league's sport exposes. "
                    + "Clients render tables and charts from this instead of hard-coding a sport.")
    StatsService.StatFields fields(@PathVariable String league) {
        return stats.fields(leagues.require(league));
    }
}
