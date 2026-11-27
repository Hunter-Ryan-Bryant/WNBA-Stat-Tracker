package com.hunterbryant.wnbastats.stats;

import com.hunterbryant.wnbastats.sport.StatLineView;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** Stat-line response shapes shared by the stats, player, team and compare endpoints. */
public final class StatLineDtos {

    private StatLineDtos() {
    }

    public record PlayerRef(String slug, String name) {
    }

    @Schema(description = "One stat line. `stats` keys and formats are described by the league's stat fields.")
    public record StatLine(
            PlayerRef player,
            @Schema(description = "Season label; null for career lines") @Nullable String season,
            @Schema(description = "Teams in stint order (several when traded mid-season)") List<String> teams,
            @Nullable String position,
            @Schema(description = "Seasons summed; career lines only") @Nullable Integer seasonsPlayed,
            @Schema(description = "Stat key to value; null when undefined (e.g. 3P% with no attempts)")
            Map<String, Number> stats) {

        public static StatLine of(StatLineView view) {
            return new StatLine(new PlayerRef(view.playerSlug(), view.playerName()), view.season(), view.teams(),
                    view.position(), view.seasonsPlayed(), view.stats());
        }
    }

    public record RankedStatLine(
            @Schema(description = "1-based rank across all pages") int rank,
            PlayerRef player,
            @Nullable String season,
            List<String> teams,
            @Nullable String position,
            @Nullable Integer seasonsPlayed,
            Map<String, Number> stats) {

        public static RankedStatLine of(int rank, StatLineView view) {
            return new RankedStatLine(rank, new PlayerRef(view.playerSlug(), view.playerName()), view.season(),
                    view.teams(), view.position(), view.seasonsPlayed(), view.stats());
        }
    }

    @Schema(description = "One season's values for a chart series")
    public record TrendPoint(String season, Map<String, Number> values) {
    }
}
