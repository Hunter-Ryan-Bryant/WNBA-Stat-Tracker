package com.hunterbryant.wnbastats.league;

import com.hunterbryant.wnbastats.season.Season;
import com.hunterbryant.wnbastats.season.SeasonService;
import com.hunterbryant.wnbastats.season.SeasonType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/leagues")
@Tag(name = "Leagues", description = "Leagues and their seasons")
class LeagueController {

    record LeagueResponse(String code, String name, String sport, String sportName, @Nullable String country,
                          boolean defaultLeague, List<SeasonType> seasonTypes, @Nullable String latestSeason,
                          SeasonService.Coverage coverage,
                          @Schema(description = "Credit for the league's data source, to show alongside its stats")
                          @Nullable String attribution,
                          @Nullable String attributionUrl) {
    }

    record SeasonResponse(String label, int startYear, @Nullable Integer gamesScheduledRegular, boolean latest) {
    }

    private final LeagueService leagues;
    private final SeasonService seasons;

    LeagueController(LeagueService leagues, SeasonService seasons) {
        this.leagues = leagues;
        this.seasons = seasons;
    }

    @GetMapping
    @Operation(summary = "List leagues", description = "Default league first.")
    List<LeagueResponse> list() {
        return leagues.all().stream().map(league -> toResponse(leagues.require(league.getCode()))).toList();
    }

    @GetMapping("/{league}")
    @Operation(summary = "Get a league")
    LeagueResponse get(@PathVariable String league) {
        return toResponse(leagues.require(league));
    }

    @GetMapping("/{league}/seasons")
    @Operation(summary = "List a league's seasons", description = "Newest first.")
    List<SeasonResponse> seasons(@PathVariable String league) {
        List<Season> all = seasons.seasons(leagues.require(league).league());
        return all.stream()
                .map(s -> new SeasonResponse(s.getLabel(), s.getStartYear(), s.getGamesScheduledRegular(),
                        s.equals(all.getFirst())))
                .toList();
    }

    private LeagueResponse toResponse(LeagueContext context) {
        League league = context.league();
        SeasonService.Coverage coverage = seasons.coverage(league);
        return new LeagueResponse(league.getCode(), league.getName(), league.getSport(),
                context.sport().displayName(), league.getCountry(), league.isDefaultLeague(),
                league.getSeasonTypes().stream().sorted().toList(), coverage.toSeason(), coverage,
                league.getAttribution(), league.getAttributionUrl());
    }
}
