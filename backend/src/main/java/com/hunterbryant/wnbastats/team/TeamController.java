package com.hunterbryant.wnbastats.team;

import com.hunterbryant.wnbastats.league.LeagueService;
import com.hunterbryant.wnbastats.season.SeasonType;
import com.hunterbryant.wnbastats.stats.StatLineDtos.StatLine;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/leagues/{league}/teams")
@Tag(name = "Teams")
class TeamController {

    private final LeagueService leagues;
    private final TeamService teams;

    TeamController(LeagueService leagues, TeamService teams) {
        this.leagues = leagues;
        this.teams = teams;
    }

    @GetMapping
    @Operation(summary = "Teams in a season, with records")
    List<TeamService.TeamSummary> list(@PathVariable String league,
                                       @RequestParam(required = false) String season,
                                       @RequestParam(required = false) SeasonType seasonType) {
        return teams.teams(leagues.require(league), season, seasonType);
    }

    @GetMapping("/{team}")
    @Operation(summary = "One team's season: record and standings placement")
    TeamService.TeamDetail get(@PathVariable String league, @PathVariable String team,
                               @RequestParam(required = false) String season,
                               @RequestParam(required = false) SeasonType seasonType) {
        return teams.team(leagues.require(league), team, season, seasonType);
    }

    @GetMapping("/{team}/roster")
    @Operation(summary = "Roster with stat lines",
            description = "Each player's stats for this team only; a traded player shows only their stint here.")
    List<StatLine> roster(@PathVariable String league, @PathVariable String team,
                          @RequestParam(required = false) String season,
                          @RequestParam(required = false) SeasonType seasonType) {
        return teams.roster(leagues.require(league), team, season, seasonType);
    }

    @GetMapping("/{team}/history")
    @Operation(summary = "A team's record in every season", description = "Newest first.")
    List<TeamService.TeamSeasonSummary> history(@PathVariable String league, @PathVariable String team,
                                                @RequestParam(required = false) SeasonType seasonType) {
        return teams.history(leagues.require(league), team, seasonType);
    }
}
