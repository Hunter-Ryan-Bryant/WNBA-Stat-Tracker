package com.hunterbryant.wnbastats.sport.basketball;

import com.hunterbryant.wnbastats.common.csv.CsvRow;
import com.hunterbryant.wnbastats.season.SeasonType;
import com.hunterbryant.wnbastats.sport.InvalidStatQueryException;
import com.hunterbryant.wnbastats.sport.PlayerSeasonLines;
import com.hunterbryant.wnbastats.sport.SportModule;
import com.hunterbryant.wnbastats.sport.SportStats;
import com.hunterbryant.wnbastats.sport.StandingRow;
import com.hunterbryant.wnbastats.sport.StatFieldDescriptor;
import com.hunterbryant.wnbastats.sport.StatKind;
import com.hunterbryant.wnbastats.sport.StatLinePage;
import com.hunterbryant.wnbastats.sport.StatLineView;
import com.hunterbryant.wnbastats.sport.StatQuery;
import com.hunterbryant.wnbastats.sport.StatScope;
import com.hunterbryant.wnbastats.sport.TeamRecordRow;
import com.hunterbryant.wnbastats.stint.PlayerStint;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Basketball: box-score stats, per-game averages, shooting percentages and W-L standings. */
@Component
public class BasketballModule implements SportModule {

    public static final String SPORT_CODE = "basketball";

    static final List<String> STAT_COLUMNS = List.of(
            "min", "pts", "oreb", "dreb", "ast", "stl", "blk", "tov", "pf",
            "fgm", "fga", "fg3m", "fg3a", "ftm", "fta");

    /** Generous upper bound used to catch unit mistakes (e.g. seconds entered as minutes). */
    private static final BigDecimal MAX_MINUTES_PER_GAME = BigDecimal.valueOf(65);

    private static final Set<String> POSITIONS = Set.of("G", "F", "C", "G-F", "F-G", "F-C", "C-F");

    private static final List<StatFieldDescriptor> STANDINGS_COLUMNS = List.of(
            new StatFieldDescriptor("wins", "Wins", "W", StatKind.COUNT, "record", true, true),
            new StatFieldDescriptor("losses", "Losses", "L", StatKind.COUNT, "record", true, false),
            new StatFieldDescriptor("win_pct", "Win percentage", "PCT", StatKind.PERCENTAGE, "record", true, true),
            new StatFieldDescriptor("games_behind", "Games behind", "GB", StatKind.DECIMAL, "record", true, false));

    private final BbStintStatsRepository stats;
    private final BbStintLineRepository stintLines;
    private final BbSeasonLineRepository seasonLines;
    private final BbCareerLineRepository careerLines;
    private final BbQualifierPolicy qualifiers;

    BasketballModule(BbStintStatsRepository stats, BbStintLineRepository stintLines, BbSeasonLineRepository seasonLines,
                     BbCareerLineRepository careerLines, BbQualifierPolicy qualifiers) {
        this.stats = stats;
        this.stintLines = stintLines;
        this.seasonLines = seasonLines;
        this.careerLines = careerLines;
        this.qualifiers = qualifiers;
    }

    @Override
    public String sportCode() {
        return SPORT_CODE;
    }

    @Override
    public String displayName() {
        return "Basketball";
    }

    @Override
    public Set<String> positions() {
        return POSITIONS;
    }

    @Override
    public List<StatFieldDescriptor> statFields() {
        return BbStatField.descriptors();
    }

    // ---- Import -------------------------------------------------------------------------------

    @Override
    public List<String> statColumns() {
        return STAT_COLUMNS;
    }

    @Override
    public SportStats parseStats(CsvRow row, int games) {
        BigDecimal minutes = row.requiredDecimal("min");
        BbStatLine line = new BbStatLine(
                minutes,
                row.requiredNonNegativeInt("pts"),
                row.requiredNonNegativeInt("oreb"),
                row.requiredNonNegativeInt("dreb"),
                row.requiredNonNegativeInt("ast"),
                row.requiredNonNegativeInt("stl"),
                row.requiredNonNegativeInt("blk"),
                row.requiredNonNegativeInt("tov"),
                row.requiredNonNegativeInt("pf"),
                row.requiredNonNegativeInt("fgm"),
                row.requiredNonNegativeInt("fga"),
                row.requiredNonNegativeInt("fg3m"),
                row.requiredNonNegativeInt("fg3a"),
                row.requiredNonNegativeInt("ftm"),
                row.requiredNonNegativeInt("fta"));
        validate(row, line, games);
        return line;
    }

    private static void validate(CsvRow row, BbStatLine line, int games) {
        if (line.minutes().signum() < 0) {
            row.error("min", "must be >= 0");
        } else if (line.minutes().compareTo(MAX_MINUTES_PER_GAME.multiply(BigDecimal.valueOf(games))) > 0) {
            row.error("min", "is more than " + MAX_MINUTES_PER_GAME + " per game over " + games + " games");
        }
        if (line.fgm() > line.fga()) {
            row.error("fgm", "made (" + line.fgm() + ") exceeds attempted (" + line.fga() + ")");
        }
        if (line.fg3m() > line.fg3a()) {
            row.error("fg3m", "made (" + line.fg3m() + ") exceeds attempted (" + line.fg3a() + ")");
        }
        if (line.fg3m() > line.fgm()) {
            row.error("fg3m", "three-pointers made (" + line.fg3m() + ") exceed field goals made (" + line.fgm() + ")");
        }
        if (line.fg3a() > line.fga()) {
            row.error("fg3a", "three-point attempts (" + line.fg3a() + ") exceed field goal attempts (" + line.fga() + ")");
        }
        if (line.ftm() > line.fta()) {
            row.error("ftm", "made (" + line.ftm() + ") exceeds attempted (" + line.fta() + ")");
        }
        if (line.points() != line.computedPoints()) {
            row.error("pts", "is " + line.points() + " but 2*fgm + fg3m + ftm = " + line.computedPoints());
        }
    }

    @Override
    public void saveStats(PlayerStint stint, SportStats parsed) {
        if (!(parsed instanceof BbStatLine line)) {
            throw new IllegalArgumentException("Expected basketball stats, got " + parsed.getClass().getName());
        }
        stats.save(new BbStintStats(stint, line));
    }

    // ---- Read side ----------------------------------------------------------------------------

    @Override
    public String defaultSortKey() {
        return BbStatField.PPG.key();
    }

    @Override
    public List<String> leaderStatKeys() {
        return List.of("ppg", "rpg", "apg", "spg", "bpg", "fg_pct", "fg3_pct", "ft_pct");
    }

    @Override
    @Transactional(readOnly = true)
    public StatLinePage queryStatLines(StatQuery query) {
        BbStatField sortField = BbStatField.fromKey(query.sort()).orElseThrow(() -> new InvalidStatQueryException(
                "sort", "Unknown basketball stat '" + query.sort() + "'. Valid keys: "
                        + Arrays.stream(BbStatField.values()).map(BbStatField::key).collect(Collectors.joining(", "))));
        if (query.team() != null && query.scope() == StatScope.CAREER) {
            throw new InvalidStatQueryException("team", "The team filter is only available for a single season");
        }
        if (query.position() != null && !POSITIONS.contains(query.position())) {
            throw new InvalidStatQueryException("position",
                    "Unknown basketball position '" + query.position() + "'. Valid positions: " + new TreeSet<>(POSITIONS));
        }

        BbQualifierPolicy.Qualifier qualifier = qualifiers.forField(sortField, query.qualified(), query.minGames());
        Sort.Direction direction = query.ascending() ? Sort.Direction.ASC : Sort.Direction.DESC;
        Sort sort = Sort.by(
                new Sort.Order(direction, sortField.property(), Sort.NullHandling.NULLS_LAST),
                Sort.Order.asc("playerName"),
                Sort.Order.asc("playerId"));
        Pageable pageable = PageRequest.of(query.page(), query.size(), sort);

        Page<? extends BbStatLineColumns> page;
        if (query.team() != null) {
            // A player can have two stints with one team (traded away and back): order them too.
            Pageable stintPageable = PageRequest.of(query.page(), query.size(), sort.and(Sort.by("stintOrder")));
            page = stintLines.findAll(filter(query, qualifier), stintPageable);
        } else if (query.scope() == StatScope.CAREER) {
            page = careerLines.findAll(filter(query, qualifier), pageable);
        } else {
            page = seasonLines.findAll(filter(query, qualifier), pageable);
        }
        List<StatLineView> lines = page.getContent().stream().map(BasketballModule::toView).toList();
        return new StatLinePage(lines, page.getTotalElements(), qualifier.description());
    }

    private static <T extends BbStatLineColumns> Specification<T> filter(StatQuery query,
                                                                       BbQualifierPolicy.Qualifier qualifier) {
        return (root, criteria, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("leagueId"), query.leagueId()));
            predicates.add(cb.equal(root.get("seasonType"), query.seasonType()));
            if (query.scope() == StatScope.SEASON) {
                predicates.add(cb.equal(root.get("seasonId"), query.seasonId()));
            }
            if (query.team() != null) {
                predicates.add(cb.equal(root.get("teamAbbr"), query.team()));
            }
            if (query.position() != null) {
                predicates.add(cb.equal(root.get("position"), query.position()));
            }
            predicates.addAll(qualifier.predicates().build(root, cb));
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    @Override
    @Transactional(readOnly = true)
    public List<PlayerSeasonLines> playerSeasons(long playerId, long leagueId, SeasonType seasonType) {
        Map<Long, List<StatLineView>> stintsBySeason = new LinkedHashMap<>();
        for (BbPlayerStintLine stint : stintLines
                .findByPlayerIdAndLeagueIdAndSeasonTypeOrderByStartYearAscStintOrderAsc(playerId, leagueId, seasonType)) {
            stintsBySeason.computeIfAbsent(stint.getSeasonId(), id -> new ArrayList<>()).add(toView(stint));
        }
        return seasonLines.findByPlayerIdAndLeagueIdAndSeasonTypeOrderByStartYearAsc(playerId, leagueId, seasonType)
                .stream()
                .map(season -> new PlayerSeasonLines(toView(season),
                        stintsBySeason.getOrDefault(season.getSeasonId(), List.of())))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<StatLineView> playerCareer(long playerId, long leagueId, SeasonType seasonType) {
        return careerLines.findByPlayerIdAndLeagueIdAndSeasonType(playerId, leagueId, seasonType)
                .map(BasketballModule::toView);
    }

    private static StatLineView toView(BbStatLineColumns line) {
        List<String> teams = line.getTeams() == null ? List.of() : List.of(line.getTeams().split("/"));
        return new StatLineView(line.getPlayerSlug(), line.getPlayerName(), line.seasonLabel(), teams,
                line.getPosition(), line.seasonsPlayed(), BbStatField.statsOf(line));
    }

    // ---- Standings ----------------------------------------------------------------------------

    @Override
    public List<StatFieldDescriptor> standingsColumns() {
        return STANDINGS_COLUMNS;
    }

    /** Orders by win percentage, then wins; games behind is measured from the group leader. */
    @Override
    public List<StandingRow> rankStandings(List<TeamRecordRow> teams) {
        List<TeamRecordRow> ordered = teams.stream()
                .sorted(Comparator.comparing(BasketballModule::winPct).reversed()
                        .thenComparing(TeamRecordRow::wins, Comparator.reverseOrder())
                        .thenComparing(TeamRecordRow::team))
                .toList();
        if (ordered.isEmpty()) {
            return List.of();
        }
        TeamRecordRow leader = ordered.getFirst();
        List<StandingRow> rows = new ArrayList<>();
        for (int i = 0; i < ordered.size(); i++) {
            TeamRecordRow team = ordered.get(i);
            Map<String, Number> values = new LinkedHashMap<>();
            values.put("wins", team.wins());
            values.put("losses", team.losses());
            values.put("win_pct", winPct(team).setScale(3, RoundingMode.HALF_UP));
            values.put("games_behind", BigDecimal.valueOf((leader.wins() - team.wins()) + (team.losses() - leader.losses()))
                    .divide(BigDecimal.TWO, 1, RoundingMode.HALF_UP));
            rows.add(new StandingRow(team.team(), i + 1, values));
        }
        return rows;
    }

    private static BigDecimal winPct(TeamRecordRow team) {
        int decided = team.wins() + team.losses();
        return decided == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(team.wins()).divide(BigDecimal.valueOf(decided), 6, RoundingMode.HALF_UP);
    }
}
