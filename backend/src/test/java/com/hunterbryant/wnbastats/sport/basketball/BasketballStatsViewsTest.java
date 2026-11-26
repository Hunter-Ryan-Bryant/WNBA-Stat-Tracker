package com.hunterbryant.wnbastats.sport.basketball;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hunterbryant.wnbastats.SampleDataTest;
import com.hunterbryant.wnbastats.season.SeasonType;
import com.hunterbryant.wnbastats.sport.InvalidStatQueryException;
import com.hunterbryant.wnbastats.sport.PlayerSeasonLines;
import com.hunterbryant.wnbastats.sport.StatLinePage;
import com.hunterbryant.wnbastats.sport.StatLineView;
import com.hunterbryant.wnbastats.sport.StatQuery;
import com.hunterbryant.wnbastats.sport.StatScope;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

/** The SQL views' math and the module's leaderboard queries, against the imported sample data. */
class BasketballStatsViewsTest extends SampleDataTest {

    @Autowired
    BasketballModule basketball;

    private List<PlayerSeasonLines> seasons(String slug, String league) {
        return basketball.playerSeasons(playerId(slug), leagueId(league), SeasonType.REGULAR);
    }

    private PlayerSeasonLines season(String slug, String label) {
        return seasons(slug, "wnba").stream().filter(s -> label.equals(s.season().season())).findFirst().orElseThrow();
    }

    private StatQuery query(String season, String sort, boolean qualified, int page, int size) {
        return new StatQuery(leagueId("wnba"), seasonId("wnba", season), SeasonType.REGULAR, StatScope.SEASON,
                null, null, qualified, null, sort, false, page, size);
    }

    private static int intStat(StatLineView line, String key) {
        return line.stats().get(key).intValue();
    }

    @Test
    void seasonLinesSumATradedPlayersStints() {
        PlayerSeasonLines traded = season(TRADED, "2024");

        assertThat(traded.season().teams()).containsExactly("HBR", "MVS");
        assertThat(traded.stints()).extracting(s -> s.teams().getFirst(), s -> intStat(s, "games"))
                .containsExactly(org.assertj.core.groups.Tuple.tuple("HBR", 19), org.assertj.core.groups.Tuple.tuple("MVS", 18));
        int points = traded.stints().stream().mapToInt(s -> intStat(s, "points")).sum();
        assertThat(intStat(traded.season(), "games")).isEqualTo(37);
        assertThat(intStat(traded.season(), "points")).isEqualTo(points);
        assertThat(traded.season().stats().get("ppg"))
                .isEqualTo(BigDecimal.valueOf(points).divide(BigDecimal.valueOf(37), 1, RoundingMode.HALF_UP));
    }

    @Test
    void careerPercentagesComeFromSummedTotalsNotAveragedSeasons() {
        StatLineView career = basketball.playerCareer(playerId(TRADED), leagueId("wnba"), SeasonType.REGULAR)
                .orElseThrow();
        List<PlayerSeasonLines> all = seasons(TRADED, "wnba");
        int fgm = all.stream().mapToInt(s -> intStat(s.season(), "fgm")).sum();
        int fga = all.stream().mapToInt(s -> intStat(s.season(), "fga")).sum();

        assertThat(career.seasonsPlayed()).isEqualTo(3);
        assertThat(career.season()).isNull();
        assertThat(career.stats().get("fg_pct"))
                .isEqualTo(BigDecimal.valueOf(fgm).divide(BigDecimal.valueOf(fga), 3, RoundingMode.HALF_UP));
    }

    @Test
    void aMissedSeasonLeavesAGapInHistory() {
        assertThat(seasons(MISSED_SEASON, "wnba")).extracting(s -> s.season().season()).containsExactly("2023", "2025");
        assertThat(basketball.playerCareer(playerId(MISSED_SEASON), leagueId("wnba"), SeasonType.REGULAR))
                .get().extracting(StatLineView::seasonsPlayed).isEqualTo(2);
    }

    @Test
    void zeroDenominatorsGiveNullNotZero() {
        for (PlayerSeasonLines season : seasons(NO_THREES, "wnba")) {
            assertThat(intStat(season.season(), "fg3a")).isZero();
            assertThat(season.season().stats().get("fg3_pct")).isNull();
            assertThat(season.season().stats().get("fg_pct")).isNotNull();
        }
        StatLineView zeroGames = season(ZERO_GAMES, "2025").season();
        assertThat(intStat(zeroGames, "games")).isZero();
        assertThat(zeroGames.stats()).containsEntry("ppg", null).containsEntry("ts_pct", null);
    }

    @Test
    void careersNeverMixLeagues() {
        int wnbaGames = seasons(SHARED, "wnba").stream().mapToInt(s -> intStat(s.season(), "games")).sum();

        assertThat(basketball.playerCareer(playerId(SHARED), leagueId("wnba"), SeasonType.REGULAR))
                .get().satisfies(c -> assertThat(intStat(c, "games")).isEqualTo(wnbaGames));
        assertThat(basketball.playerCareer(playerId(SHARED), leagueId("testbb"), SeasonType.REGULAR))
                .get().satisfies(c -> assertThat(intStat(c, "games")).isEqualTo(10));
    }

    @Test
    void qualifiedLeaderboardMatchesAnIndependentSqlRanking() {
        List<String> expected = jdbc.queryForList("""
                select player_slug from v_bb_player_season
                where league_id = ? and season_id = ? and season_type = 'REGULAR'
                  and games > 0 and games >= max_games * 0.5
                order by ppg desc, player_name, player_id""", String.class, leagueId("wnba"), seasonId("wnba", "2025"));

        StatLinePage page = basketball.queryStatLines(query("2025", "ppg", true, 0, 100));

        assertThat(page.lines()).extracting(StatLineView::playerSlug).containsExactlyElementsOf(expected);
        assertThat(page.totalElements()).isEqualTo(expected.size());
        assertThat(page.qualifier()).isEqualTo("at least 50% of team games played");
    }

    @Test
    void percentageLeadersNeedAttempts() {
        StatLinePage page = basketball.queryStatLines(query("2025", "fg3_pct", true, 0, 100));

        assertThat(page.lines()).isNotEmpty().allSatisfy(line ->
                assertThat(intStat(line, "fg3a")).isGreaterThanOrEqualTo(intStat(line, "games")));
        assertThat(page.qualifier()).isEqualTo("at least 50% of team games played; at least 1 FG3A per game");
    }

    @Test
    void paginationIsStableAndNullsSortLastInBothDirections() {
        List<String> whole = basketball.queryStatLines(query("2025", "fg3_pct", false, 0, 100)).lines().stream()
                .map(StatLineView::playerSlug).toList();
        List<String> paged = new ArrayList<>();
        for (int page = 0; page < 7; page++) {
            basketball.queryStatLines(query("2025", "fg3_pct", false, page, 4)).lines()
                    .forEach(l -> paged.add(l.playerSlug()));
        }
        assertThat(paged).containsExactlyElementsOf(whole);

        StatLinePage descending = basketball.queryStatLines(query("2025", "fg3_pct", false, 0, 100));
        StatLinePage ascending = basketball.queryStatLines(new StatQuery(leagueId("wnba"), seasonId("wnba", "2025"),
                SeasonType.REGULAR, StatScope.SEASON, null, null, false, null, "fg3_pct", true, 0, 100));
        assertThat(descending.lines().getFirst().stats().get("fg3_pct")).isNotNull();
        assertThat(descending.lines().getLast().stats().get("fg3_pct")).isNull();
        assertThat(ascending.lines().getFirst().stats().get("fg3_pct")).isNotNull();
        assertThat(ascending.lines().getLast().stats().get("fg3_pct")).isNull();
    }

    @Test
    void teamFilterShowsOnlyThatTeamsStint() {
        StatLinePage mvs = basketball.queryStatLines(new StatQuery(leagueId("wnba"), seasonId("wnba", "2024"),
                SeasonType.REGULAR, StatScope.SEASON, "MVS", null, false, null, "games", false, 0, 50));

        assertThat(mvs.lines()).extracting(StatLineView::teams).containsOnly(List.of("MVS"));
        assertThat(mvs.lines()).filteredOn(l -> l.playerSlug().equals(TRADED)).singleElement()
                .satisfies(l -> assertThat(intStat(l, "games")).isEqualTo(18));
    }

    @Test
    void positionAndMinimumGamesFilters() {
        StatLinePage guards = basketball.queryStatLines(new StatQuery(leagueId("wnba"), seasonId("wnba", "2025"),
                SeasonType.REGULAR, StatScope.SEASON, null, "G", false, null, "apg", false, 0, 50));
        StatLinePage ironWomen = basketball.queryStatLines(new StatQuery(leagueId("wnba"), seasonId("wnba", "2025"),
                SeasonType.REGULAR, StatScope.SEASON, null, null, false, 42, "ppg", false, 0, 50));

        // Exact match: "G" does not include combo positions like "G-F".
        assertThat(guards.lines()).hasSize(8).extracting(StatLineView::position).containsOnly("G");
        assertThat(ironWomen.lines()).isNotEmpty().allSatisfy(l -> assertThat(intStat(l, "games")).isGreaterThanOrEqualTo(42));
        assertThat(ironWomen.qualifier()).isEqualTo("at least 42 games played");
    }

    @Test
    void careerLeaderboardCoversEveryPlayerOnce() {
        StatLinePage careers = basketball.queryStatLines(new StatQuery(leagueId("wnba"), null, SeasonType.REGULAR,
                StatScope.CAREER, null, null, false, null, "points", false, 0, 100));

        long players = id("""
                select count(distinct s.player_id) from player_stint s join team_season ts on ts.id = s.team_season_id
                join team t on t.id = ts.team_id join league l on l.id = t.league_id where l.code = 'wnba'""");
        assertThat(careers.totalElements()).isEqualTo(players);
        assertThat(careers.lines()).extracting(StatLineView::playerSlug).doesNotHaveDuplicates();
    }

    @Test
    void rejectsUnknownSortsPositionsAndCareerTeamFilters() {
        assertThatThrownBy(() -> basketball.queryStatLines(query("2025", "bogus", true, 0, 10)))
                .isInstanceOf(InvalidStatQueryException.class).hasMessageContaining("Unknown basketball stat 'bogus'");
        assertThatThrownBy(() -> basketball.queryStatLines(new StatQuery(leagueId("wnba"), seasonId("wnba", "2025"),
                SeasonType.REGULAR, StatScope.SEASON, null, "QB", false, null, "ppg", false, 0, 10)))
                .isInstanceOf(InvalidStatQueryException.class).hasMessageContaining("position 'QB'");
        assertThatThrownBy(() -> basketball.queryStatLines(new StatQuery(leagueId("wnba"), null, SeasonType.REGULAR,
                StatScope.CAREER, "HBR", null, false, null, "ppg", false, 0, 10)))
                .isInstanceOf(InvalidStatQueryException.class);
    }

    /** The schema is ready for playoffs: a playoff stint never leaks into regular-season numbers. */
    @Test
    @Transactional
    void playoffRowsStayOutOfRegularSeasonLines() {
        long player = playerId(SHARED);
        StatLineView regularBefore = season(SHARED, "2025").season();
        StatLineView careerBefore = basketball.playerCareer(player, leagueId("wnba"), SeasonType.REGULAR).orElseThrow();

        long stint = id("""
                insert into player_stint (player_id, team_season_id, season_type, stint_order, position, games, games_started)
                select player_id, team_season_id, 'PLAYOFFS', 1, position, 3, 3 from player_stint
                where player_id = ? and season_type = 'REGULAR'
                  and team_season_id in (select ts.id from team_season ts join season s on s.id = ts.season_id
                                         join league l on l.id = s.league_id where l.code = 'wnba' and s.label = '2025')
                returning id""", player);
        jdbc.update("""
                insert into bb_stint_stats (stint_id, minutes, points, oreb, dreb, ast, stl, blk, tov, pf,
                                            fgm, fga, fg3m, fg3a, ftm, fta)
                values (?, 90, 50, 2, 10, 15, 3, 1, 6, 7, 18, 40, 6, 15, 8, 10)""", stint);

        assertThat(season(SHARED, "2025").season().stats()).isEqualTo(regularBefore.stats());
        assertThat(basketball.playerCareer(player, leagueId("wnba"), SeasonType.REGULAR).orElseThrow().stats())
                .isEqualTo(careerBefore.stats());
        List<PlayerSeasonLines> playoffs = basketball.playerSeasons(player, leagueId("wnba"), SeasonType.PLAYOFFS);
        assertThat(playoffs).singleElement().satisfies(p -> {
            assertThat(intStat(p.season(), "points")).isEqualTo(50);
            assertThat(p.season().stats().get("ppg")).isEqualTo(new BigDecimal("16.7"));
        });
    }

    @Test
    void statMapsFollowFieldOrderAndRounding() {
        Map<String, Number> stats = season(TRADED, "2024").season().stats();

        assertThat(stats.keySet()).containsExactlyElementsOf(
                basketball.statFields().stream().map(f -> f.key()).toList());
        assertThat(((BigDecimal) stats.get("ppg")).scale()).isEqualTo(1);
        assertThat(((BigDecimal) stats.get("ts_pct")).scale()).isEqualTo(3);
        assertThat(stats.get("points")).isInstanceOf(Integer.class);
    }
}
