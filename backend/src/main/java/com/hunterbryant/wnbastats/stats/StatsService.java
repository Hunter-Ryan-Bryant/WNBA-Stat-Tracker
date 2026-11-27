package com.hunterbryant.wnbastats.stats;

import com.hunterbryant.wnbastats.common.web.BadRequestException;
import com.hunterbryant.wnbastats.common.web.PageResponse;
import com.hunterbryant.wnbastats.league.LeagueContext;
import com.hunterbryant.wnbastats.season.Season;
import com.hunterbryant.wnbastats.season.SeasonService;
import com.hunterbryant.wnbastats.season.SeasonType;
import com.hunterbryant.wnbastats.sport.StatFieldDescriptor;
import com.hunterbryant.wnbastats.sport.StatLinePage;
import com.hunterbryant.wnbastats.sport.StatQuery;
import com.hunterbryant.wnbastats.sport.StatScope;
import com.hunterbryant.wnbastats.stats.StatLineDtos.RankedStatLine;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Leaderboards and stat tables for any sport, delegating stat logic to the league's module. */
@Service
@Transactional(readOnly = true)
public class StatsService {

    /** Leaderboard filters, as received from the API. Null means "default". */
    public record StatsRequest(String season, SeasonType seasonType, StatScope scope, String team, String position,
                               boolean qualified, Integer minGames, String sort, boolean ascending, int page,
                               int size) {
    }

    @Schema(description = "A page of ranked stat lines plus the filters that produced it")
    public record StatsPage(String league, @Nullable String season, SeasonType seasonType, StatScope scope,
                            @Nullable String team,
                            String sort, String direction,
                            @Schema(description = "Eligibility rule applied for the sort stat, if any") @Nullable String qualifier,
                            List<RankedStatLine> content, int page, int size, long totalElements, int totalPages) {
    }

    public record LeaderBoard(StatFieldDescriptor field, @Nullable String qualifier, List<RankedStatLine> leaders) {
    }

    public record Leaders(String league, String season, SeasonType seasonType, List<LeaderBoard> boards) {
    }

    public record StatFields(String sport, String sportName, String defaultSort, List<String> leaderStats,
                             List<String> positions, List<StatFieldDescriptor> fields,
                             List<StatFieldDescriptor> standingsColumns) {
    }

    private final SeasonService seasons;

    StatsService(SeasonService seasons) {
        this.seasons = seasons;
    }

    public StatsPage players(LeagueContext league, StatsRequest request) {
        SeasonType seasonType = seasons.resolveType(league.league(), request.seasonType());
        StatScope scope = request.scope() == null ? StatScope.SEASON : request.scope();
        Season season = scope == StatScope.SEASON ? seasons.resolve(league.league(), request.season()) : null;
        String sort = request.sort() == null ? league.sport().defaultSortKey() : request.sort();

        StatQuery query = new StatQuery(league.leagueId(), season == null ? null : season.getId(), seasonType, scope,
                request.team(), request.position(), request.qualified(), request.minGames(), sort,
                request.ascending(), request.page(), request.size());
        StatLinePage page = league.sport().queryStatLines(query);
        return new StatsPage(league.code(), season == null ? null : season.getLabel(), seasonType, scope,
                request.team(), sort, request.ascending() ? "asc" : "desc", page.qualifier(),
                rank(page, request.page(), request.size()), request.page(), request.size(), page.totalElements(),
                PageResponse.totalPages(page.totalElements(), request.size()));
    }

    public Leaders leaders(LeagueContext league, String seasonLabel, SeasonType requestedType, List<String> statKeys,
                           int limit) {
        SeasonType seasonType = seasons.resolveType(league.league(), requestedType);
        Season season = seasons.resolve(league.league(), seasonLabel);
        Map<String, StatFieldDescriptor> fields = fieldsByKey(league);
        List<String> keys = statKeys == null || statKeys.isEmpty() ? league.sport().leaderStatKeys() : statKeys;

        List<LeaderBoard> boards = new ArrayList<>();
        for (String key : keys) {
            StatFieldDescriptor field = fields.get(key);
            if (field == null) {
                throw new BadRequestException("stats", "Unknown stat '" + key + "'");
            }
            StatLinePage page = league.sport().queryStatLines(new StatQuery(league.leagueId(), season.getId(),
                    seasonType, StatScope.SEASON, null, null, true, null, key, !field.higherIsBetter(), 0, limit));
            boards.add(new LeaderBoard(field, page.qualifier(), rank(page, 0, limit)));
        }
        return new Leaders(league.code(), season.getLabel(), seasonType, boards);
    }

    public StatFields fields(LeagueContext league) {
        Set<String> positions = league.sport().positions();
        return new StatFields(league.sport().sportCode(), league.sport().displayName(),
                league.sport().defaultSortKey(), league.sport().leaderStatKeys(),
                positions.stream().sorted().toList(), league.sport().statFields(),
                league.sport().standingsColumns());
    }

    /** Stat descriptors keyed by stat key, in the module's display order. */
    public static Map<String, StatFieldDescriptor> fieldsByKey(LeagueContext league) {
        Map<String, StatFieldDescriptor> fields = new LinkedHashMap<>();
        league.sport().statFields().forEach(f -> fields.put(f.key(), f));
        return fields;
    }

    private static List<RankedStatLine> rank(StatLinePage page, int pageNumber, int size) {
        List<RankedStatLine> ranked = new ArrayList<>();
        for (int i = 0; i < page.lines().size(); i++) {
            ranked.add(RankedStatLine.of(pageNumber * size + i + 1, page.lines().get(i)));
        }
        return ranked;
    }
}
