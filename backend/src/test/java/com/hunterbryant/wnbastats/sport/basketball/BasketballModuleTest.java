package com.hunterbryant.wnbastats.sport.basketball;

import static org.assertj.core.api.Assertions.assertThat;

import com.hunterbryant.wnbastats.common.csv.CsvFile;
import com.hunterbryant.wnbastats.common.csv.CsvRow;
import com.hunterbryant.wnbastats.common.csv.ValidationError;
import com.hunterbryant.wnbastats.common.csv.ValidationErrors;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class BasketballModuleTest {

    private static final String HEADER = String.join(",", BasketballModule.STAT_COLUMNS);

    private final BasketballModule module = new BasketballModule(null, null, null, null, null);
    private final ValidationErrors errors = new ValidationErrors();

    /** Columns: min,pts,oreb,dreb,ast,stl,blk,tov,pf,fgm,fga,fg3m,fg3a,ftm,fta */
    private CsvRow row(String values) throws IOException {
        byte[] csv = (HEADER + "\n" + values + "\n").getBytes(StandardCharsets.UTF_8);
        return CsvFile.read(new ByteArrayInputStream(csv), "stats.csv", BasketballModule.STAT_COLUMNS, errors)
                .rows().getFirst();
    }

    private List<String> messages() {
        return errors.asList().stream().map(ValidationError::toString).toList();
    }

    @Test
    void parsesAConsistentLine() throws IOException {
        // 2*fgm(8) + fg3m(2) + ftm(4) = 22
        BbStatLine line = (BbStatLine) module.parseStats(row("34.5,22,2,6,5,1,0,3,2,8,15,2,5,4,4"), 1);

        assertThat(errors.isEmpty()).as("%s", errors).isTrue();
        assertThat(line.minutes()).isEqualByComparingTo(new BigDecimal("34.5"));
        assertThat(line.points()).isEqualTo(22);
        assertThat(line.computedPoints()).isEqualTo(22);
    }

    @Test
    void pointsMustMatchMadeShots() throws IOException {
        module.parseStats(row("34.5,25,2,6,5,1,0,3,2,8,15,2,5,4,4"), 1);

        assertThat(messages()).containsExactly("stats.csv:2 [pts] is 25 but 2*fgm + fg3m + ftm = 22");
    }

    @Test
    void madeShotsCannotExceedAttempts() throws IOException {
        // fgm 9 > fga 8; fg3m 3 > fg3a 2; ftm 5 > fta 4; pts consistent with the made values.
        module.parseStats(row("30,26,0,0,0,0,0,0,0,9,8,3,2,5,4"), 1);

        assertThat(messages()).containsExactly(
                "stats.csv:2 [fgm] made (9) exceeds attempted (8)",
                "stats.csv:2 [fg3m] made (3) exceeds attempted (2)",
                "stats.csv:2 [ftm] made (5) exceeds attempted (4)");
    }

    @Test
    void threesAreASubsetOfFieldGoals() throws IOException {
        // fg3m 5 > fgm 4 and fg3a 12 > fga 10
        module.parseStats(row("30,13,0,0,0,0,0,0,0,4,10,5,12,0,0"), 1);

        assertThat(messages()).contains(
                "stats.csv:2 [fg3m] three-pointers made (5) exceed field goals made (4)",
                "stats.csv:2 [fg3a] three-point attempts (12) exceed field goal attempts (10)");
    }

    @Test
    void minutesMustBePlausibleForGamesPlayed() throws IOException {
        module.parseStats(row("140,0,0,0,0,0,0,0,0,0,0,0,0,0,0"), 2);
        module.parseStats(row("5,0,0,0,0,0,0,0,0,0,0,0,0,0,0"), 0);

        assertThat(messages()).containsExactly(
                "stats.csv:2 [min] is more than 65 per game over 2 games",
                "stats.csv:2 [min] is more than 65 per game over 0 games");
    }

    @Test
    void negativeCountsAreRejected() throws IOException {
        module.parseStats(row("10,0,-1,0,0,0,0,0,0,0,0,0,0,0,0"), 1);

        assertThat(messages()).containsExactly("stats.csv:2 [oreb] must be >= 0, got -1");
    }

    @Test
    void standingsOrderByWinPctThenWinsWithGamesBehindFromTheLeader() {
        List<com.hunterbryant.wnbastats.sport.StandingRow> rows = module.rankStandings(List.of(
                new com.hunterbryant.wnbastats.sport.TeamRecordRow("CCC", 25, 15, null),
                new com.hunterbryant.wnbastats.sport.TeamRecordRow("AAA", 30, 10, null),
                new com.hunterbryant.wnbastats.sport.TeamRecordRow("BBB", 25, 15, null),
                new com.hunterbryant.wnbastats.sport.TeamRecordRow("DDD", 0, 0, null)));

        assertThat(rows).extracting(r -> r.team(), r -> r.rank()).containsExactly(
                org.assertj.core.groups.Tuple.tuple("AAA", 1), org.assertj.core.groups.Tuple.tuple("BBB", 2),
                org.assertj.core.groups.Tuple.tuple("CCC", 3), org.assertj.core.groups.Tuple.tuple("DDD", 4));
        assertThat(rows.get(1).values()).containsEntry("win_pct", new BigDecimal("0.625"))
                .containsEntry("games_behind", new BigDecimal("5.0"));
        assertThat(rows.get(0).values()).containsEntry("games_behind", new BigDecimal("0.0"));
        assertThat(rows.get(3).values()).containsEntry("win_pct", new BigDecimal("0.000"))
                .containsEntry("games_behind", new BigDecimal("10.0"));
        assertThat(module.rankStandings(List.of())).isEmpty();
    }

    @Test
    void exposesEveryStatFieldOnceWithSnakeCaseKeys() {
        assertThat(module.statFields()).extracting(f -> f.key()).doesNotHaveDuplicates()
                .contains("ppg", "rpg", "apg", "fg_pct", "fg3_pct", "ft_pct", "ts_pct");
        assertThat(BbStatField.fromKey("ppg")).contains(BbStatField.PPG);
        assertThat(BbStatField.fromKey("PPG")).isEmpty();
    }
}
