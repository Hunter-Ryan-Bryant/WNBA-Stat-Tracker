package com.hunterbryant.wnbastats.sport.basketball;

import com.hunterbryant.wnbastats.common.csv.CsvRow;
import com.hunterbryant.wnbastats.sport.SportModule;
import com.hunterbryant.wnbastats.sport.SportStats;
import com.hunterbryant.wnbastats.sport.StatFieldDescriptor;
import com.hunterbryant.wnbastats.stint.PlayerStint;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;

/** Basketball: box-score stats, per-game averages and shooting percentages. */
@Component
public class BasketballModule implements SportModule {

    public static final String SPORT_CODE = "basketball";

    static final List<String> STAT_COLUMNS = List.of(
            "min", "pts", "oreb", "dreb", "ast", "stl", "blk", "tov", "pf",
            "fgm", "fga", "fg3m", "fg3a", "ftm", "fta");

    /** Generous upper bound used to catch unit mistakes (e.g. seconds entered as minutes). */
    private static final BigDecimal MAX_MINUTES_PER_GAME = BigDecimal.valueOf(65);

    private static final Set<String> POSITIONS = Set.of("G", "F", "C", "G-F", "F-G", "F-C", "C-F");

    private final BbStintStatsRepository stats;

    BasketballModule(BbStintStatsRepository stats) {
        this.stats = stats;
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
}
