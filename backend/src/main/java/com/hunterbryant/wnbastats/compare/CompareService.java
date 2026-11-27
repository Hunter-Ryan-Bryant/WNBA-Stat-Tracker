package com.hunterbryant.wnbastats.compare;

import com.hunterbryant.wnbastats.common.web.BadRequestException;
import com.hunterbryant.wnbastats.common.web.NotFoundException;
import com.hunterbryant.wnbastats.league.LeagueContext;
import com.hunterbryant.wnbastats.player.Player;
import com.hunterbryant.wnbastats.player.PlayerRepository;
import com.hunterbryant.wnbastats.player.PlayerService;
import com.hunterbryant.wnbastats.season.Season;
import com.hunterbryant.wnbastats.season.SeasonService;
import com.hunterbryant.wnbastats.season.SeasonType;
import com.hunterbryant.wnbastats.sport.PlayerSeasonLines;
import com.hunterbryant.wnbastats.sport.StatFieldDescriptor;
import com.hunterbryant.wnbastats.stats.StatLineDtos.PlayerRef;
import com.hunterbryant.wnbastats.stats.StatLineDtos.StatLine;
import com.hunterbryant.wnbastats.stats.StatLineDtos.TrendPoint;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Side-by-side comparison of 2–4 players within one league. */
@Service
@Transactional(readOnly = true)
public class CompareService {

    public static final String CAREER = "career";
    static final int MIN_PLAYERS = 2;
    static final int MAX_PLAYERS = 4;

    public record ComparedPlayer(
            PlayerRef player,
            @Schema(description = "The compared line; null if the player has no stats for that season")
            @Nullable StatLine line,
            @Schema(description = "Every season in this league, for trend charts") List<TrendPoint> trend) {
    }

    public record Comparison(String league, @Schema(description = "Season label, or 'career'") String season,
                             SeasonType seasonType, SeasonService.Coverage coverage,
                             List<StatFieldDescriptor> fields, List<ComparedPlayer> players) {
    }

    private final PlayerRepository players;
    private final SeasonService seasons;

    CompareService(PlayerRepository players, SeasonService seasons) {
        this.players = players;
        this.seasons = seasons;
    }

    public Comparison compare(LeagueContext league, List<String> slugs, String seasonParam, SeasonType requestedType) {
        List<String> distinct = new ArrayList<>(new LinkedHashSet<>(slugs));
        if (distinct.size() < MIN_PLAYERS || distinct.size() > MAX_PLAYERS) {
            throw new BadRequestException("players",
                    "Compare " + MIN_PLAYERS + " to " + MAX_PLAYERS + " different players; got " + distinct.size());
        }
        SeasonType seasonType = seasons.resolveType(league.league(), requestedType);
        boolean career = CAREER.equalsIgnoreCase(seasonParam);
        Season season = career ? null : seasons.resolve(league.league(), seasonParam);

        Map<String, Player> bySlug = players.findBySlugIn(distinct).stream()
                .collect(Collectors.toMap(Player::getSlug, Function.identity()));
        List<String> missing = distinct.stream().filter(s -> !bySlug.containsKey(s)).toList();
        if (!missing.isEmpty()) {
            throw new NotFoundException("player", String.join(", ", missing));
        }

        List<String> statKeys = league.sport().statFields().stream().map(StatFieldDescriptor::key).toList();
        List<ComparedPlayer> compared = new ArrayList<>();
        for (String slug : distinct) {
            Player player = bySlug.get(slug);
            StatLine line;
            if (career) {
                line = league.sport().playerCareer(player.getId(), league.leagueId(), seasonType)
                        .map(StatLine::of).orElse(null);
            } else {
                line = league.sport().playerSeasons(player.getId(), league.leagueId(), seasonType).stream()
                        .map(PlayerSeasonLines::season)
                        .filter(s -> season.getLabel().equals(s.season()))
                        .findFirst().map(StatLine::of).orElse(null);
            }
            List<TrendPoint> trend = PlayerService.trendPoints(league, player.getId(), seasonType, statKeys);
            compared.add(new ComparedPlayer(new PlayerRef(player.getSlug(), player.getDisplayName()), line, trend));
        }
        return new Comparison(league.code(), career ? CAREER : season.getLabel(), seasonType,
                seasons.coverage(league.league()), league.sport().statFields(), compared);
    }
}
