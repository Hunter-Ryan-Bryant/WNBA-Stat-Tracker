package com.hunterbryant.wnbastats;

import static org.assertj.core.api.Assertions.assertThat;

import com.hunterbryant.wnbastats.importer.DataImporter;
import com.hunterbryant.wnbastats.importer.ImportProperties.ImportOptions;
import com.hunterbryant.wnbastats.importer.ImportReport;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

/**
 * Base for read-side tests: one application context (and Postgres container) shared by every
 * subclass, with the fictional sample dataset freshly imported before each test class.
 * Subclasses must not modify data outside a rolled-back {@code @Transactional} test.
 *
 * <p>Sample-data facts used in assertions come from {@code tools/sample-data/generate.mjs}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@TestPropertySource(properties = "app.cors.allowed-origins=https://frontend.example")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class SampleDataTest {

    public static final String TRADED = "jordan-abernathy";      // 2024: HBR (19 g) then MVS (18 g)
    public static final String MISSED_SEASON = "hayden-nakamura"; // plays 2023 and 2025 only
    public static final String NO_THREES = "emerson-sorensen";    // center, 0 3PA every season
    public static final String ZERO_GAMES = "finley-fairbanks";   // 2025 RVR, 0 games
    public static final String SHARED = "blake-beaumont";         // wnba and testbb

    @Autowired
    protected DataImporter importer;

    @Autowired
    protected JdbcTemplate jdbc;

    @BeforeAll
    void loadSampleData() {
        jdbc.execute("TRUNCATE league, player RESTART IDENTITY CASCADE");
        String location = Path.of("sample-data").toAbsolutePath().toUri().toString();
        ImportReport report = importer.importAll(ImportOptions.everything(location));
        assertThat(report.hasFailures()).as("sample data import: %s", report).isFalse();
    }

    protected long id(String sql, Object... args) {
        return jdbc.queryForObject(sql, Long.class, args);
    }

    protected long leagueId(String code) {
        return id("select id from league where code = ?", code);
    }

    protected long seasonId(String league, String label) {
        return id("select s.id from season s join league l on l.id = s.league_id where l.code = ? and s.label = ?",
                league, label);
    }

    protected long playerId(String slug) {
        return id("select id from player where slug = ?", slug);
    }
}
