package com.hunterbryant.wnbastats.importer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.hunterbryant.wnbastats.TestcontainersConfiguration;
import com.hunterbryant.wnbastats.importer.ImportProperties.ImportOptions;
import com.hunterbryant.wnbastats.importer.ImportReport.SeasonResult;
import com.hunterbryant.wnbastats.importer.ImportReport.Status;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Comparator;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * End-to-end importer behaviour against real Postgres, using the fictional sample dataset in
 * {@code backend/sample-data/} (see its README for the edge cases it contains).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(TestcontainersConfiguration.class)
class DataImporterTest {

    static final Path SAMPLE_DATA = Path.of("sample-data").toAbsolutePath();

    // Slugs and values from the generated sample data (tools/sample-data/generate.mjs).
    static final String TRADED = "jordan-abernathy";
    static final String SHARED = "blake-beaumont";
    static final String ZERO_GAMES = "finley-fairbanks";

    @Autowired
    DataImporter importer;

    @Autowired
    JdbcTemplate jdbc;

    @TempDir
    Path tempDir;

    @BeforeEach
    void emptyDatabase() {
        jdbc.execute("TRUNCATE league, player RESTART IDENTITY CASCADE");
    }

    @Test
    void importsBothLeaguesFromTheSampleData() {
        ImportReport report = run(SAMPLE_DATA, false);

        assertThat(report.hasFailures()).as("%s", report).isFalse();
        assertThat(report.seasons())
                .extracting(SeasonResult::league, SeasonResult::season, SeasonResult::status)
                .containsExactly(
                        tuple("wnba", "2023", Status.IMPORTED),
                        tuple("wnba", "2024", Status.IMPORTED),
                        tuple("wnba", "2025", Status.IMPORTED),
                        tuple("testbb", "2025", Status.IMPORTED));
        assertThat(report.seasons().get(2).counts()).isEqualTo(Map.of("teams", 7, "players", 28, "stints", 28));

        assertThat(count("select count(*) from league")).isEqualTo(2);
        assertThat(count("select count(*) from season")).isEqualTo(4);
        assertThat(count("select count(*) from conference")).isEqualTo(2);
        assertThat(count("select count(*) from team t join league l on l.id = t.league_id where l.code = 'wnba'"))
                .isEqualTo(7);
        assertThat(count("select count(*) from bb_stint_stats")).isEqualTo(count("select count(*) from player_stint"));
        // testbb has no conferences; its team seasons carry none.
        assertThat(count("""
                select count(*) from team_season ts join team t on t.id = ts.team_id
                join league l on l.id = t.league_id where l.code = 'testbb' and ts.conference_id is null"""))
                .isEqualTo(2);
        assertThat(jdbc.queryForObject("select code from league where is_default", String.class)).isEqualTo("wnba");
    }

    @Test
    void storesTradedPlayersAsOneStintPerTeam() {
        run(SAMPLE_DATA, false);

        List<Map<String, Object>> stints = jdbc.queryForList("""
                select t.abbreviation, s.stint_order, s.games
                from player_stint s
                join player p on p.id = s.player_id
                join team_season ts on ts.id = s.team_season_id
                join team t on t.id = ts.team_id
                join season se on se.id = ts.season_id
                where p.slug = ? and se.label = '2024'
                order by s.stint_order""", TRADED);

        assertThat(stints).extracting(m -> m.get("abbreviation"), m -> m.get("stint_order"), m -> m.get("games"))
                .containsExactly(tuple("HBR", 1, 19), tuple("MVS", 2, 18));
    }

    @Test
    void playersAreGlobalAcrossLeaguesAndBlankBiosDontEraseKnownValues() {
        run(SAMPLE_DATA, false);

        assertThat(count("select count(*) from player where slug = '" + SHARED + "'")).isEqualTo(1);
        assertThat(jdbc.queryForList("""
                select distinct l.code from player_stint s
                join player p on p.id = s.player_id
                join team_season ts on ts.id = s.team_season_id
                join team t on t.id = ts.team_id
                join league l on l.id = t.league_id
                where p.slug = ? order by l.code""", String.class, SHARED))
                .containsExactly("testbb", "wnba");
        // The testbb file lists only the shared player's name; the wnba bio must survive.
        assertThat(jdbc.queryForObject("select height_in from player where slug = ?", Integer.class, SHARED))
                .isNotNull();
        assertThat(jdbc.queryForObject("select s.games from player_stint s join player p on p.id = s.player_id "
                + "where p.slug = ?", Integer.class, ZERO_GAMES)).isZero();
    }

    @Test
    void secondRunSkipsUnchangedSeasons() {
        run(SAMPLE_DATA, false);
        long maxStintId = count("select max(id) from player_stint");

        ImportReport second = run(SAMPLE_DATA, false);

        assertThat(second.seasons()).extracting(SeasonResult::status).containsOnly(Status.SKIPPED);
        assertThat(count("select max(id) from player_stint")).isEqualTo(maxStintId);
        assertThat(count("select count(*) from import_run")).isEqualTo(4);
    }

    @Test
    void forcedRunReplacesSeasonsWithoutDuplicates() {
        run(SAMPLE_DATA, false);
        long stints = count("select count(*) from player_stint");

        ImportReport forced = run(SAMPLE_DATA, true);

        assertThat(forced.seasons()).extracting(SeasonResult::status).containsOnly(Status.IMPORTED);
        assertThat(count("select count(*) from player_stint")).isEqualTo(stints);
        assertThat(count("select count(*) from team_season_record")).isEqualTo(6 + 6 + 7 + 2);
    }

    @Test
    void changingOneFileReimportsOnlyThatSeason() {
        Path data = copySampleData();
        run(data, false);

        edit(data.resolve("wnba/seasons/2024/teams.csv"),
                "HBR,Harbor City,Hurricanes,EAST,24,16", "HBR,Harbor City,Hurricanes,EAST,25,15");
        ImportReport report = run(data, false);

        assertThat(report.seasons()).extracting(SeasonResult::season, SeasonResult::status).containsExactly(
                tuple("2023", Status.SKIPPED), tuple("2024", Status.IMPORTED),
                tuple("2025", Status.SKIPPED), tuple("2025", Status.SKIPPED));
        assertThat(count("""
                select r.wins from team_season_record r
                join team_season ts on ts.id = r.team_season_id
                join team t on t.id = ts.team_id join season s on s.id = ts.season_id
                where t.abbreviation = 'HBR' and s.label = '2024'""")).isEqualTo(25);
    }

    @Test
    void invalidSeasonReportsEveryProblemAndWritesNothing() {
        Path data = copySampleData();
        Path stats = data.resolve("wnba/seasons/2024/player_stats.csv");
        edit(stats, "avery-reyes,HBR,1,G,38,,1106.7,386,", "avery-reyes,HBR,1,G,38,,1106.7,999,");
        append(stats, "jordan-abernathy,TOT,3,G,37,25,1021.0,457,17,72,156,37,5,69,61,158,384,69,181,72,87");
        append(stats, "nobody-at-all,HBR,1,G,1,0,10.0,2,0,0,0,0,0,0,0,1,1,0,0,0,0");

        ImportReport report = run(data, false);

        SeasonResult failed = report.seasons().get(1);
        assertThat(failed.status()).isEqualTo(Status.FAILED);
        assertThat(failed.errors()).anySatisfy(e -> assertThat(e)
                .startsWith("wnba/seasons/2024/player_stats.csv:2 [pts] is 999 but 2*fgm + fg3m + ftm = 386"));
        assertThat(failed.errors()).anySatisfy(e -> assertThat(e).contains("[team] season-total (TOT) rows"));
        assertThat(failed.errors()).anySatisfy(e -> assertThat(e).contains("'nobody-at-all' is not listed"));
        // The other seasons are unaffected; nothing from 2024 was written.
        assertThat(report.seasons()).extracting(SeasonResult::status)
                .containsExactly(Status.IMPORTED, Status.FAILED, Status.IMPORTED, Status.IMPORTED);
        assertThat(count("select count(*) from season where label = '2024'")).isZero();
        assertThat(report.hasFailures()).isTrue();
    }

    @Test
    void failedReimportKeepsThePreviousData() {
        Path data = copySampleData();
        run(data, false);
        long stints2024 = stintCount("2024");

        edit(data.resolve("wnba/seasons/2024/player_stats.csv"), "avery-reyes,HBR,1,G,38,,", "avery-reyes,HBR,1,G,38,39,");
        ImportReport report = run(data, true);

        assertThat(report.seasons().get(1).status()).isEqualTo(Status.FAILED);
        assertThat(report.seasons().get(1).errors()).singleElement().asString().contains("[gs] must be between 0 and g");
        assertThat(stintCount("2024")).isEqualTo(stints2024);
    }

    @Test
    void teamsDroppedFromASeasonFileAreRemovedFromThatSeason() {
        Path data = copySampleData();
        run(data, false);
        assertThat(teamSeasonCount("BSW", "2025")).isEqualTo(1);

        Path season = data.resolve("wnba/seasons/2025");
        removeLinesContaining(season.resolve("teams.csv"), "BSW,");
        removeLinesContaining(season.resolve("player_stats.csv"), ",BSW,");
        ImportReport report = run(data, false);

        assertThat(report.hasFailures()).as("%s", report).isFalse();
        assertThat(teamSeasonCount("BSW", "2025")).isZero();
        assertThat(count("select count(*) from team where abbreviation = 'BSW'")).as("team itself is kept").isEqualTo(1);
    }

    @Test
    void catalogProblemsStopTheRunBeforeAnySeason() {
        Path data = copySampleData();
        edit(data.resolve("leagues.csv"), "testbb,Test Basketball League,basketball", "testbb,Test Basketball League,curling");

        ImportReport report = run(data, false);

        assertThat(report.catalogErrors()).singleElement().asString()
                .startsWith("leagues.csv:3 [sport] no sport module for 'curling'");
        assertThat(report.seasons()).isEmpty();
        assertThat(count("select count(*) from league")).isZero();
    }

    @Test
    void missingColumnsAreReportedAgainstTheHeader() {
        Path data = copySampleData();
        edit(data.resolve("wnba/seasons/2023/player_stats.csv"), ",ftm,fta\n", ",ftm,free_throws\n");

        ImportReport report = run(data, false);

        assertThat(report.seasons().getFirst().errors())
                .containsExactly("wnba/seasons/2023/player_stats.csv:1 [fta] required column is missing");
    }

    @Test
    void storesTheLeaguesDataAttribution() {
        Path data = copySampleData();
        edit(data.resolve("leagues.csv"), "season_types,is_default\n", "season_types,is_default,attribution,attribution_url\n");
        edit(data.resolve("leagues.csv"), "REGULAR,true\n", "REGULAR,true,\"Stats from Example, CC BY 4.0\",https://example.org/data\n");
        edit(data.resolve("leagues.csv"), "REGULAR,false\n", "REGULAR,false,,\n");

        assertThat(run(data, false).hasFailures()).isFalse();

        assertThat(jdbc.queryForMap("select attribution, attribution_url from league where code = 'wnba'"))
                .containsEntry("attribution", "Stats from Example, CC BY 4.0")
                .containsEntry("attribution_url", "https://example.org/data");
        assertThat(jdbc.queryForObject("select attribution from league where code = 'testbb'", String.class)).isNull();
    }

    @Test
    void rejectsAnAttributionLinkThatIsNotAWebAddress() {
        Path data = copySampleData();
        edit(data.resolve("leagues.csv"), "season_types,is_default\n", "season_types,is_default,attribution_url\n");
        edit(data.resolve("leagues.csv"), "REGULAR,true\n", "REGULAR,true,javascript:alert(1)\n");
        edit(data.resolve("leagues.csv"), "REGULAR,false\n", "REGULAR,false,\n");

        assertThat(run(data, false).catalogErrors()).singleElement().asString()
                .contains("[attribution_url] must be an http(s) URL");
    }

    @Test
    void pruningRemovesWhatTheDatasetNoLongerContains() {
        run(SAMPLE_DATA, false);
        Path data = withoutTestLeagueOrSeason2023();

        ImportReport report = importer.importAll(ImportOptions.everything(data.toUri().toString()).pruning());

        assertThat(report.hasFailures()).as("%s", report).isFalse();
        assertThat(jdbc.queryForList("select code from league", String.class)).containsExactly("wnba");
        assertThat(jdbc.queryForList("select label from season order by label", String.class))
                .containsExactly("2024", "2025");
        assertThat(count("select count(*) from team where abbreviation in ('ALP', 'BTA')")).isZero();
        assertThat(count("select count(*) from player where slug = '" + SHARED + "'"))
                .as("the shared player still has WNBA stints").isEqualTo(1);
        assertThat(count("select count(*) from player p where not exists "
                + "(select 1 from player_stint s where s.player_id = p.id)")).as("no orphaned players").isZero();
        assertThat(count("select count(*) from import_run r where not exists "
                + "(select 1 from season s where s.id = r.season_id)")).isZero();
    }

    @Test
    void pruningIsOffByDefault() {
        run(SAMPLE_DATA, false);

        run(withoutTestLeagueOrSeason2023(), false);

        assertThat(count("select count(*) from league")).isEqualTo(2);
        assertThat(count("select count(*) from season")).isEqualTo(4);
    }

    @Test
    void aFailedImportPrunesNothing() {
        run(SAMPLE_DATA, false);
        Path data = withoutTestLeagueOrSeason2023();
        edit(data.resolve("wnba/seasons/2024/player_stats.csv"), ",ftm,fta\n", ",ftm,free_throws\n");

        ImportReport report = importer.importAll(ImportOptions.everything(data.toUri().toString()).forced().pruning());

        assertThat(report.hasFailures()).isTrue();
        assertThat(count("select count(*) from league")).isEqualTo(2);
        assertThat(count("select count(*) from season")).isEqualTo(4);
    }

    @Test
    void aPartialImportPrunesNothing() {
        run(SAMPLE_DATA, false);
        Path data = withoutTestLeagueOrSeason2023();

        importer.importAll(new ImportOptions(data.toUri().toString(), Set.of("wnba"), Set.of(), false, true));

        assertThat(count("select count(*) from league")).isEqualTo(2);
    }

    // ---- helpers ------------------------------------------------------------------------------

    private ImportReport run(Path root, boolean force) {
        ImportOptions options = ImportOptions.everything(root.toUri().toString());
        return importer.importAll(force ? options.forced() : options);
    }

    private long count(String sql) {
        Long value = jdbc.queryForObject(sql, Long.class);
        return value == null ? 0 : value;
    }

    private long stintCount(String seasonLabel) {
        return jdbc.queryForObject("""
                select count(*) from player_stint s join team_season ts on ts.id = s.team_season_id
                join season se on se.id = ts.season_id join league l on l.id = se.league_id
                where l.code = 'wnba' and se.label = ?""", Long.class, seasonLabel);
    }

    private long teamSeasonCount(String team, String seasonLabel) {
        return jdbc.queryForObject("""
                select count(*) from team_season ts join team t on t.id = ts.team_id
                join season s on s.id = ts.season_id where t.abbreviation = ? and s.label = ?""",
                Long.class, team, seasonLabel);
    }

    /** The sample data minus the second league and the 2023 WNBA season. */
    private Path withoutTestLeagueOrSeason2023() {
        Path data = copySampleData();
        removeLinesContaining(data.resolve("leagues.csv"), "testbb,");
        deleteRecursively(data.resolve("testbb"));
        deleteRecursively(data.resolve("wnba/seasons/2023"));
        return data;
    }

    private static void deleteRecursively(Path dir) {
        try (Stream<Path> paths = Files.walk(dir)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.delete(path);
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Path copySampleData() {
        try (Stream<Path> files = Files.walk(SAMPLE_DATA)) {
            for (Path source : files.toList()) {
                Path target = tempDir.resolve(SAMPLE_DATA.relativize(source).toString());
                if (Files.isDirectory(source)) {
                    Files.createDirectories(target);
                } else {
                    Files.copy(source, target);
                }
            }
            return tempDir;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void edit(Path file, String from, String to) {
        String content = read(file);
        assertThat(content).as("fixture text in %s", file).contains(from);
        write(file, content.replaceFirst(java.util.regex.Pattern.quote(from),
                java.util.regex.Matcher.quoteReplacement(to)));
    }

    private static void append(Path file, String line) {
        write(file, read(file) + line + "\n");
    }

    private static void removeLinesContaining(Path file, String fragment) {
        String kept = read(file).lines().filter(l -> !l.contains(fragment))
                .reduce(new StringBuilder(), (sb, l) -> sb.append(l).append('\n'), StringBuilder::append).toString();
        write(file, kept);
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void write(Path file, String content) {
        try {
            Files.writeString(file, content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
