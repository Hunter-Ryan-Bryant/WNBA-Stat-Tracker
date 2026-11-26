package com.hunterbryant.wnbastats.player;

import com.hunterbryant.wnbastats.common.web.PageResponse;
import com.hunterbryant.wnbastats.season.SeasonType;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/players")
@Tag(name = "Players", description = "Players are global: one profile across every league they've played in")
class PlayerController {

    private final PlayerService players;

    PlayerController(PlayerService players) {
        this.players = players;
    }

    @GetMapping
    @Operation(summary = "Search players", description = "By name (case-insensitive substring), optionally within a league.")
    PageResponse<PlayerService.PlayerSummary> search(
            @Parameter(description = "Name fragment") @RequestParam(required = false) @Size(max = 64) String q,
            @Parameter(description = "League code") @RequestParam(required = false) String league,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "25") @Min(1) @Max(100) int size) {
        return players.search(q, league, page, size);
    }

    @GetMapping("/{slug}")
    @Operation(summary = "Player profile",
            description = "Bio plus, for each league, every season (with per-team stints) and the career line. "
                    + "Career lines cover only the seasons this dataset includes (see coverage).")
    PlayerService.PlayerDetail get(@PathVariable String slug,
                                   @RequestParam(required = false) SeasonType seasonType) {
        return players.detail(slug, seasonType);
    }

    @GetMapping("/{slug}/trend")
    @Operation(summary = "Season-by-season values for charts")
    PlayerService.Trend trend(
            @PathVariable String slug,
            @Parameter(description = "League code; optional when the player has played in one league")
            @RequestParam(required = false) String league,
            @Parameter(description = "Stat keys; defaults to the sport's featured stats")
            @RequestParam(required = false) List<String> stats,
            @RequestParam(required = false) SeasonType seasonType) {
        return players.trend(slug, league, stats, seasonType);
    }
}
