package com.hunterbryant.wnbastats.player;

import com.hunterbryant.wnbastats.common.web.BadRequestException;
import com.hunterbryant.wnbastats.common.web.NotFoundException;
import com.hunterbryant.wnbastats.common.web.PageResponse;
import com.hunterbryant.wnbastats.league.League;
import com.hunterbryant.wnbastats.league.LeagueContext;
import com.hunterbryant.wnbastats.league.LeagueService;
import com.hunterbryant.wnbastats.season.SeasonService;
import com.hunterbryant.wnbastats.season.SeasonType;
import com.hunterbryant.wnbastats.sport.PlayerSeasonLines;
import com.hunterbryant.wnbastats.sport.StatLineView;
import com.hunterbryant.wnbastats.stats.StatLineDtos.PlayerRef;
import com.hunterbryant.wnbastats.stats.StatLineDtos.StatLine;
import com.hunterbryant.wnbastats.stats.StatLineDtos.TrendPoint;
import com.hunterbryant.wnbastats.stats.StatsService;
import com.hunterbryant.wnbastats.stint.PlayerStint;
import com.hunterbryant.wnbastats.stint.PlayerStintRepository;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Players are global: one profile with a section per league they've played in. */
@Service
@Transactional(readOnly = true)
public class PlayerService {

    public record PlayerSummary(String slug, String displayName, List<String> leagues) {
    }

    public record Stint(String team, @Nullable String position, Map<String, Number> stats) {
    }

    public record PlayerSeason(String season, List<String> teams, @Nullable String position, Map<String, Number> stats,
                               @Schema(description = "Per-team lines; more than one when traded mid-season")
                               List<Stint> stints) {
    }

    public record PlayerLeague(String league, String leagueName, String sport, SeasonType seasonType,
                               @Schema(description = "Seasons this league has data for; career lines cover only this range")
                               SeasonService.Coverage coverage,
                               List<PlayerSeason> seasons,
                               @Nullable StatLine career) {
    }

    public record PlayerDetail(String slug, String displayName, @Nullable String firstName,
                               @Nullable String lastName, @Nullable Integer heightInches,
                               @Nullable LocalDate birthDate, @Nullable String college, @Nullable String country,
                               List<PlayerLeague> leagues) {
    }

    public record Trend(PlayerRef player, String league, SeasonType seasonType, List<String> stats,
                        List<TrendPoint> points) {
    }

    private final PlayerRepository players;
    private final PlayerStintRepository stints;
    private final LeagueService leagues;
    private final SeasonService seasons;

    PlayerService(PlayerRepository players, PlayerStintRepository stints, LeagueService leagues,
                  SeasonService seasons) {
        this.players = players;
        this.stints = stints;
        this.leagues = leagues;
        this.seasons = seasons;
    }

    public PageResponse<PlayerSummary> search(String query, String leagueCode, int page, int size) {
        League league = leagueCode == null ? null : leagues.require(leagueCode).league();
        Specification<Player> spec = (root, criteria, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (query != null && !query.isBlank()) {
                predicates.add(cb.like(cb.lower(root.get("displayName")),
                        "%" + escapeLike(query.strip().toLowerCase(Locale.ROOT)) + "%", '\\'));
            }
            if (league != null) {
                Subquery<Long> inLeague = criteria.subquery(Long.class);
                Root<PlayerStint> stint = inLeague.from(PlayerStint.class);
                Join<Object, Object> team = stint.join("teamSeason").join("team");
                inLeague.select(stint.get("id"))
                        .where(cb.equal(stint.get("player"), root), cb.equal(team.get("league"), league));
                predicates.add(cb.exists(inLeague));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        Page<Player> result = players.findAll(spec, PageRequest.of(page, size, Sort.by("displayName", "slug")));

        Map<Long, TreeSet<String>> leaguesByPlayer = new LinkedHashMap<>();
        if (!result.isEmpty()) {
            for (Object[] row : stints.findLeagueCodesByPlayerIds(result.map(Player::getId).getContent())) {
                leaguesByPlayer.computeIfAbsent((Long) row[0], id -> new TreeSet<>()).add((String) row[1]);
            }
        }
        return PageResponse.of(result, p -> new PlayerSummary(p.getSlug(), p.getDisplayName(),
                List.copyOf(leaguesByPlayer.getOrDefault(p.getId(), new TreeSet<>()))));
    }

    public PlayerDetail detail(String slug, SeasonType requestedType) {
        Player player = require(slug);
        List<PlayerLeague> sections = new ArrayList<>();
        for (League league : stints.findLeaguesOf(player)) {
            LeagueContext context = leagues.require(league.getCode());
            SeasonType seasonType = seasons.resolveType(league, requestedType);
            List<PlayerSeason> playerSeasons = context.sport()
                    .playerSeasons(player.getId(), league.getId(), seasonType).stream()
                    .map(PlayerService::toSeason)
                    .toList();
            StatLine career = context.sport().playerCareer(player.getId(), league.getId(), seasonType)
                    .map(StatLine::of).orElse(null);
            sections.add(new PlayerLeague(league.getCode(), league.getName(), league.getSport(), seasonType,
                    seasons.coverage(league), playerSeasons, career));
        }
        return new PlayerDetail(player.getSlug(), player.getDisplayName(), player.getFirstName(), player.getLastName(),
                player.getHeightInches(), player.getBirthDate(), player.getCollege(), player.getCountry(), sections);
    }

    /**
     * Season-by-season values for charts.
     *
     * @param leagueCode league to chart; may be omitted when the player has played in only one
     * @param statKeys   stats to include; defaults to the sport's featured stats
     */
    public Trend trend(String slug, String leagueCode, List<String> statKeys, SeasonType requestedType) {
        Player player = require(slug);
        LeagueContext league = leagueFor(player, leagueCode);
        SeasonType seasonType = seasons.resolveType(league.league(), requestedType);
        List<String> keys = statKeys == null || statKeys.isEmpty() ? league.sport().leaderStatKeys() : statKeys;
        validateStatKeys(league, keys);
        List<TrendPoint> points = trendPoints(league, player.getId(), seasonType, keys);
        return new Trend(new PlayerRef(player.getSlug(), player.getDisplayName()), league.code(), seasonType, keys,
                points);
    }

    /** One point per season, restricted to {@code keys}. Shared with the compare endpoint. */
    public static List<TrendPoint> trendPoints(LeagueContext league, long playerId, SeasonType seasonType,
                                               List<String> keys) {
        return league.sport().playerSeasons(playerId, league.leagueId(), seasonType).stream()
                .map(lines -> {
                    Map<String, Number> values = new LinkedHashMap<>();
                    keys.forEach(key -> values.put(key, lines.season().stats().get(key)));
                    return new TrendPoint(lines.season().season(), values);
                })
                .toList();
    }

    public static void validateStatKeys(LeagueContext league, List<String> keys) {
        var known = StatsService.fieldsByKey(league).keySet();
        List<String> unknown = keys.stream().filter(k -> !known.contains(k)).toList();
        if (!unknown.isEmpty()) {
            throw new BadRequestException("stats", "Unknown stat(s) " + unknown + " for " + league.league().getName());
        }
    }

    public Player require(String slug) {
        return players.findBySlug(slug).orElseThrow(() -> new NotFoundException("player", slug));
    }

    private LeagueContext leagueFor(Player player, String leagueCode) {
        List<League> playerLeagues = stints.findLeaguesOf(player);
        if (leagueCode != null) {
            boolean played = playerLeagues.stream().anyMatch(l -> l.getCode().equals(leagueCode));
            if (!played) {
                throw new NotFoundException("player league", player.getSlug() + " in " + leagueCode);
            }
            return leagues.require(leagueCode);
        }
        if (playerLeagues.isEmpty()) {
            throw new NotFoundException("player stats", player.getSlug());
        }
        if (playerLeagues.size() > 1) {
            // Prefer the default league, otherwise ask the caller to choose.
            return playerLeagues.stream().filter(League::isDefaultLeague).findFirst()
                    .map(l -> leagues.require(l.getCode()))
                    .orElseThrow(() -> new BadRequestException("league", player.getDisplayName()
                            + " has played in several leagues; pass one of "
                            + playerLeagues.stream().map(League::getCode).toList()));
        }
        return leagues.require(playerLeagues.getFirst().getCode());
    }

    private static PlayerSeason toSeason(PlayerSeasonLines lines) {
        StatLineView season = lines.season();
        List<Stint> seasonStints = lines.stints().stream()
                .map(s -> new Stint(s.teams().isEmpty() ? null : s.teams().getFirst(), s.position(), s.stats()))
                .toList();
        return new PlayerSeason(season.season(), season.teams(), season.position(), season.stats(), seasonStints);
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }
}
