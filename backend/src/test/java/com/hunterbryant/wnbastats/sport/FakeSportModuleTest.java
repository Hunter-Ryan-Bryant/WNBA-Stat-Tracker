package com.hunterbryant.wnbastats.sport;

import static org.assertj.core.api.Assertions.assertThat;

import com.hunterbryant.wnbastats.TestcontainersConfiguration;
import com.hunterbryant.wnbastats.common.csv.CsvRow;
import com.hunterbryant.wnbastats.league.League;
import com.hunterbryant.wnbastats.league.LeagueRepository;
import com.hunterbryant.wnbastats.player.Player;
import com.hunterbryant.wnbastats.player.PlayerRepository;
import com.hunterbryant.wnbastats.season.Season;
import com.hunterbryant.wnbastats.season.SeasonRepository;
import com.hunterbryant.wnbastats.season.SeasonType;
import com.hunterbryant.wnbastats.stint.PlayerStint;
import com.hunterbryant.wnbastats.stint.PlayerStintRepository;
import com.hunterbryant.wnbastats.team.Team;
import com.hunterbryant.wnbastats.team.TeamRepository;
import com.hunterbryant.wnbastats.team.TeamSeason;
import com.hunterbryant.wnbastats.team.TeamSeasonRecord;
import com.hunterbryant.wnbastats.team.TeamSeasonRecordRepository;
import com.hunterbryant.wnbastats.team.TeamSeasonRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/**
 * Proves the core is sport-agnostic: a made-up sport ("fakeball", with goals and points-based
 * standings) plugs in as one extra bean, and the unchanged core API serves its leagues: stat
 * fields, leaderboards, standings, team pages and player profiles. No core code knows this sport.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, FakeSportModuleTest.FakeSportConfig.class})
class FakeSportModuleTest {

    /** A soccer-like sport: wins are worth 3 points, draws 1; the leaderboard is goals. */
    static class FakeballModule implements SportModule {

        static final List<StatFieldDescriptor> FIELDS = List.of(
                new StatFieldDescriptor("goals", "Goals", "G", StatKind.COUNT, "scoring", true, true),
                new StatFieldDescriptor("goals_per_game", "Goals per game", "G/GP", StatKind.PER_GAME, "scoring", true, true));

        @Override
        public String sportCode() {
            return "fakeball";
        }

        @Override
        public String displayName() {
            return "Fakeball";
        }

        @Override
        public Set<String> positions() {
            return Set.of("FW", "GK");
        }

        @Override
        public List<StatFieldDescriptor> statFields() {
            return FIELDS;
        }

        @Override
        public List<String> statColumns() {
            return List.of("goals");
        }

        @Override
        public SportStats parseStats(CsvRow row, int games) {
            return new SportStats() {
            };
        }

        @Override
        public void saveStats(PlayerStint stint, SportStats stats) {
        }

        @Override
        public String defaultSortKey() {
            return "goals";
        }

        @Override
        public List<String> leaderStatKeys() {
            return List.of("goals");
        }

        @Override
        public StatLinePage queryStatLines(StatQuery query) {
            if (!query.sort().equals("goals")) {
                throw new InvalidStatQueryException("sort", "fakeball only sorts by goals");
            }
            return new StatLinePage(List.of(
                    line("kit-striker", "Kit Striker", 12),
                    line("sam-keeper", "Sam Keeper", 0)), 2, "fakeball has no qualifiers");
        }

        @Override
        public List<PlayerSeasonLines> playerSeasons(long playerId, long leagueId, SeasonType seasonType) {
            return List.of(new PlayerSeasonLines(line("kit-striker", "Kit Striker", 12), List.of()));
        }

        @Override
        public Optional<StatLineView> playerCareer(long playerId, long leagueId, SeasonType seasonType) {
            return Optional.of(line("kit-striker", "Kit Striker", 12));
        }

        @Override
        public List<StatFieldDescriptor> standingsColumns() {
            return List.of(new StatFieldDescriptor("points", "Points", "PTS", StatKind.COUNT, "record", true, true));
        }

        @Override
        public List<StandingRow> rankStandings(List<TeamRecordRow> teams) {
            List<TeamRecordRow> ordered = teams.stream()
                    .sorted(Comparator.comparingInt(FakeballModule::points).reversed()).toList();
            List<StandingRow> rows = new ArrayList<>();
            for (int i = 0; i < ordered.size(); i++) {
                rows.add(new StandingRow(ordered.get(i).team(), i + 1, Map.of("points", points(ordered.get(i)))));
            }
            return rows;
        }

        private static int points(TeamRecordRow t) {
            return 3 * t.wins() + (t.ties() == null ? 0 : t.ties());
        }

        private static StatLineView line(String slug, String name, int goals) {
            Map<String, Number> stats = new LinkedHashMap<>();
            stats.put("goals", goals);
            stats.put("goals_per_game", goals / 10.0);
            return new StatLineView(slug, name, "2025-26", List.of("RED"), "FW", null, stats);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class FakeSportConfig {
        @Bean
        FakeballModule fakeballModule() {
            return new FakeballModule();
        }
    }

    @Autowired
    MockMvcTester mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    LeagueRepository leagues;

    @Autowired
    SeasonRepository seasons;

    @Autowired
    TeamRepository teams;

    @Autowired
    TeamSeasonRepository teamSeasons;

    @Autowired
    TeamSeasonRecordRepository records;

    @Autowired
    PlayerRepository players;

    @Autowired
    PlayerStintRepository stints;

    @BeforeEach
    void createAFakeballLeague() {
        jdbc.execute("TRUNCATE league, player RESTART IDENTITY CASCADE");
        League league = leagues.save(new League("fakeball-league", "Fakeball League", "fakeball"));
        Season season = seasons.save(new Season(league, "2025-26", 2025));
        TeamSeason red = teamSeasons.save(new TeamSeason(teams.save(new Team(league, "RED", "Red City", "Reds")), season, null));
        TeamSeason blu = teamSeasons.save(new TeamSeason(teams.save(new Team(league, "BLU", "Blue Bay", "Blues")), season, null));
        records.save(new TeamSeasonRecord(red, SeasonType.REGULAR, 5, 3, 2));  // 17 points
        records.save(new TeamSeasonRecord(blu, SeasonType.REGULAR, 6, 4, 0));  // 18 points: ranks first on points
        Player kit = players.save(new Player("kit-striker", "Kit Striker"));
        stints.save(new PlayerStint(kit, red, SeasonType.REGULAR, 1, "FW", 10, 10));
    }

    @Test
    void leagueReportsItsSport() {
        assertThat(mvc.get().uri("/api/v1/leagues/fakeball-league")).hasStatusOk().bodyJson()
                .extractingPath("$.sportName").isEqualTo("Fakeball");
    }

    @Test
    void statFieldsComeFromTheModule() {
        assertThat(mvc.get().uri("/api/v1/leagues/fakeball-league/stats/fields")).hasStatusOk().bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$.fields[*].key").asArray().containsExactly("goals", "goals_per_game");
                    assertThat(json).extractingPath("$.defaultSort").isEqualTo("goals");
                    assertThat(json).extractingPath("$.positions").asArray().containsExactly("FW", "GK");
                });
    }

    @Test
    void leaderboardIsRankedByTheCore() {
        assertThat(mvc.get().uri("/api/v1/leagues/fakeball-league/stats/players")).hasStatusOk().bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$.season").isEqualTo("2025-26");
                    assertThat(json).extractingPath("$.sort").isEqualTo("goals");
                    assertThat(json).extractingPath("$.content[*].rank").asArray().containsExactly(1, 2);
                    assertThat(json).extractingPath("$.content[0].stats.goals").isEqualTo(12);
                    assertThat(json).extractingPath("$.qualifier").isEqualTo("fakeball has no qualifiers");
                });
        assertThat(mvc.get().uri("/api/v1/leagues/fakeball-league/stats/players?sort=ppg"))
                .hasStatus4xxClientError().bodyJson().extractingPath("$.detail").isEqualTo("fakeball only sorts by goals");
    }

    @Test
    void standingsUseTheSportsRules() {
        assertThat(mvc.get().uri("/api/v1/leagues/fakeball-league/standings")).hasStatusOk().bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$.columns[*].key").asArray().containsExactly("points");
                    assertThat(json).extractingPath("$.groups[0].name").isEqualTo("League");
                    assertThat(json).extractingPath("$.groups[0].rows[*].team.abbreviation").asArray()
                            .containsExactly("BLU", "RED");
                    assertThat(json).extractingPath("$.groups[0].rows[1].values.points").isEqualTo(17);
                });
        assertThat(mvc.get().uri("/api/v1/leagues/fakeball-league/teams/RED")).hasStatusOk().bodyJson()
                .satisfies(json -> {
                    assertThat(json).extractingPath("$.ties").isEqualTo(2);
                    assertThat(json).extractingPath("$.standing.rank").isEqualTo(2);
                });
    }

    @Test
    void playerProfilesWorkForAnySport() {
        assertThat(mvc.get().uri("/api/v1/players/kit-striker")).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.leagues[0].sport").isEqualTo("fakeball");
            assertThat(json).extractingPath("$.leagues[0].seasons[0].stats.goals").isEqualTo(12);
            assertThat(json).extractingPath("$.leagues[0].career.stats.goals").isEqualTo(12);
        });
    }
}
