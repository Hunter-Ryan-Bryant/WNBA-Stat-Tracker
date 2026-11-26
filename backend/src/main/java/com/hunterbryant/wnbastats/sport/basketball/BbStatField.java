package com.hunterbryant.wnbastats.sport.basketball;

import com.hunterbryant.wnbastats.sport.StatFieldDescriptor;
import com.hunterbryant.wnbastats.sport.StatKind;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Every basketball stat the API exposes, mapped to its view column. The enum is also the sort
 * whitelist: leaderboard sort keys resolve through {@link #fromKey} and anything else is rejected,
 * so request input never reaches a query as a property name.
 */
public enum BbStatField {
    GAMES("games", "Games played", "GP", StatKind.COUNT, "general", true, BbStatLineColumns::getGames),
    GAMES_STARTED("games_started", "Games started", "GS", StatKind.COUNT, "general", true, BbStatLineColumns::getGamesStarted),
    MINUTES("minutes", "Minutes", "MIN", StatKind.DECIMAL, "general", true, BbStatLineColumns::getMinutes),
    MPG("mpg", "Minutes per game", "MPG", StatKind.PER_GAME, "general", true, BbStatLineColumns::getMpg),

    POINTS("points", "Points", "PTS", StatKind.COUNT, "scoring", true, BbStatLineColumns::getPoints),
    PPG("ppg", "Points per game", "PPG", StatKind.PER_GAME, "scoring", true, BbStatLineColumns::getPpg),

    REBOUNDS("rebounds", "Rebounds", "REB", StatKind.COUNT, "rebounding", true, BbStatLineColumns::getRebounds),
    RPG("rpg", "Rebounds per game", "RPG", StatKind.PER_GAME, "rebounding", true, BbStatLineColumns::getRpg),
    OREB("oreb", "Offensive rebounds", "OREB", StatKind.COUNT, "rebounding", true, BbStatLineColumns::getOreb),
    ORPG("orpg", "Offensive rebounds per game", "ORPG", StatKind.PER_GAME, "rebounding", true, BbStatLineColumns::getOrpg),
    DREB("dreb", "Defensive rebounds", "DREB", StatKind.COUNT, "rebounding", true, BbStatLineColumns::getDreb),
    DRPG("drpg", "Defensive rebounds per game", "DRPG", StatKind.PER_GAME, "rebounding", true, BbStatLineColumns::getDrpg),

    ASSISTS("assists", "Assists", "AST", StatKind.COUNT, "playmaking", true, BbStatLineColumns::getAssists),
    APG("apg", "Assists per game", "APG", StatKind.PER_GAME, "playmaking", true, BbStatLineColumns::getApg),
    TURNOVERS("turnovers", "Turnovers", "TOV", StatKind.COUNT, "playmaking", false, BbStatLineColumns::getTurnovers),
    TOPG("topg", "Turnovers per game", "TOPG", StatKind.PER_GAME, "playmaking", false, BbStatLineColumns::getTopg),

    STEALS("steals", "Steals", "STL", StatKind.COUNT, "defense", true, BbStatLineColumns::getSteals),
    SPG("spg", "Steals per game", "SPG", StatKind.PER_GAME, "defense", true, BbStatLineColumns::getSpg),
    BLOCKS("blocks", "Blocks", "BLK", StatKind.COUNT, "defense", true, BbStatLineColumns::getBlocks),
    BPG("bpg", "Blocks per game", "BPG", StatKind.PER_GAME, "defense", true, BbStatLineColumns::getBpg),
    FOULS("fouls", "Personal fouls", "PF", StatKind.COUNT, "defense", false, BbStatLineColumns::getFouls),

    FGM("fgm", "Field goals made", "FGM", StatKind.COUNT, "shooting", true, BbStatLineColumns::getFgm),
    FGA("fga", "Field goals attempted", "FGA", StatKind.COUNT, "shooting", true, BbStatLineColumns::getFga),
    FG_PCT("fg_pct", "Field goal percentage", "FG%", StatKind.PERCENTAGE, "shooting", true, BbStatLineColumns::getFgPct),
    FG3M("fg3m", "Three-pointers made", "3PM", StatKind.COUNT, "shooting", true, BbStatLineColumns::getFg3m),
    FG3A("fg3a", "Three-pointers attempted", "3PA", StatKind.COUNT, "shooting", true, BbStatLineColumns::getFg3a),
    FG3_PCT("fg3_pct", "Three-point percentage", "3P%", StatKind.PERCENTAGE, "shooting", true, BbStatLineColumns::getFg3Pct),
    FTM("ftm", "Free throws made", "FTM", StatKind.COUNT, "shooting", true, BbStatLineColumns::getFtm),
    FTA("fta", "Free throws attempted", "FTA", StatKind.COUNT, "shooting", true, BbStatLineColumns::getFta),
    FT_PCT("ft_pct", "Free throw percentage", "FT%", StatKind.PERCENTAGE, "shooting", true, BbStatLineColumns::getFtPct),
    EFG_PCT("efg_pct", "Effective field goal percentage", "eFG%", StatKind.PERCENTAGE, "shooting", true, BbStatLineColumns::getEfgPct),
    TS_PCT("ts_pct", "True shooting percentage", "TS%", StatKind.PERCENTAGE, "shooting", true, BbStatLineColumns::getTsPct);

    private final StatFieldDescriptor descriptor;
    private final String property;
    private final Function<BbStatLineColumns, Number> getter;

    BbStatField(String key, String label, String abbreviation, StatKind kind, String group, boolean higherIsBetter,
                Function<BbStatLineColumns, Number> getter) {
        this.descriptor = new StatFieldDescriptor(key, label, abbreviation, kind, group, true, higherIsBetter);
        this.property = snakeToCamel(key);
        this.getter = getter;
    }

    public String key() {
        return descriptor.key();
    }

    public StatKind kind() {
        return descriptor.kind();
    }

    public StatFieldDescriptor descriptor() {
        return descriptor;
    }

    /** JPA property name of the view column, e.g. {@code fg3Pct}. */
    String property() {
        return property;
    }

    /** The value from a view row, rounded for display (1 decimal; 3 for percentages). */
    Number valueOf(BbStatLineColumns line) {
        Number raw = getter.apply(line);
        if (raw instanceof BigDecimal decimal) {
            int scale = kind() == StatKind.PERCENTAGE ? 3 : 1;
            return decimal.setScale(scale, RoundingMode.HALF_UP);
        }
        return raw;
    }

    public static Optional<BbStatField> fromKey(String key) {
        return Arrays.stream(values()).filter(f -> f.key().equals(key)).findFirst();
    }

    static List<StatFieldDescriptor> descriptors() {
        return Arrays.stream(values()).map(BbStatField::descriptor).toList();
    }

    /** Every stat of a view row in declaration order. */
    static Map<String, Number> statsOf(BbStatLineColumns line) {
        Map<String, Number> stats = new LinkedHashMap<>();
        for (BbStatField field : values()) {
            stats.put(field.key(), field.valueOf(line));
        }
        return stats;
    }

    private static String snakeToCamel(String key) {
        StringBuilder sb = new StringBuilder();
        boolean upper = false;
        for (char c : key.toCharArray()) {
            if (c == '_') {
                upper = true;
            } else {
                sb.append(upper ? Character.toUpperCase(c) : c);
                upper = false;
            }
        }
        return sb.toString();
    }
}
