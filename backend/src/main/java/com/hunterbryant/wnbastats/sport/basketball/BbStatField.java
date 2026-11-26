package com.hunterbryant.wnbastats.sport.basketball;

import com.hunterbryant.wnbastats.sport.StatFieldDescriptor;
import com.hunterbryant.wnbastats.sport.StatKind;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Every basketball stat the API exposes. The enum is also the sort whitelist: leaderboard sort
 * keys are resolved through {@link #fromKey} and anything else is rejected.
 */
public enum BbStatField {
    GAMES("games", "Games played", "GP", StatKind.COUNT, "general", true),
    GAMES_STARTED("games_started", "Games started", "GS", StatKind.COUNT, "general", true),
    MINUTES("minutes", "Minutes", "MIN", StatKind.DECIMAL, "general", true),
    MPG("mpg", "Minutes per game", "MPG", StatKind.PER_GAME, "general", true),

    POINTS("points", "Points", "PTS", StatKind.COUNT, "scoring", true),
    PPG("ppg", "Points per game", "PPG", StatKind.PER_GAME, "scoring", true),

    REBOUNDS("rebounds", "Rebounds", "REB", StatKind.COUNT, "rebounding", true),
    RPG("rpg", "Rebounds per game", "RPG", StatKind.PER_GAME, "rebounding", true),
    OREB("oreb", "Offensive rebounds", "OREB", StatKind.COUNT, "rebounding", true),
    ORPG("orpg", "Offensive rebounds per game", "ORPG", StatKind.PER_GAME, "rebounding", true),
    DREB("dreb", "Defensive rebounds", "DREB", StatKind.COUNT, "rebounding", true),
    DRPG("drpg", "Defensive rebounds per game", "DRPG", StatKind.PER_GAME, "rebounding", true),

    ASSISTS("assists", "Assists", "AST", StatKind.COUNT, "playmaking", true),
    APG("apg", "Assists per game", "APG", StatKind.PER_GAME, "playmaking", true),
    TURNOVERS("turnovers", "Turnovers", "TOV", StatKind.COUNT, "playmaking", false),
    TOPG("topg", "Turnovers per game", "TOPG", StatKind.PER_GAME, "playmaking", false),

    STEALS("steals", "Steals", "STL", StatKind.COUNT, "defense", true),
    SPG("spg", "Steals per game", "SPG", StatKind.PER_GAME, "defense", true),
    BLOCKS("blocks", "Blocks", "BLK", StatKind.COUNT, "defense", true),
    BPG("bpg", "Blocks per game", "BPG", StatKind.PER_GAME, "defense", true),
    FOULS("fouls", "Personal fouls", "PF", StatKind.COUNT, "defense", false),

    FGM("fgm", "Field goals made", "FGM", StatKind.COUNT, "shooting", true),
    FGA("fga", "Field goals attempted", "FGA", StatKind.COUNT, "shooting", true),
    FG_PCT("fg_pct", "Field goal percentage", "FG%", StatKind.PERCENTAGE, "shooting", true),
    FG3M("fg3m", "Three-pointers made", "3PM", StatKind.COUNT, "shooting", true),
    FG3A("fg3a", "Three-pointers attempted", "3PA", StatKind.COUNT, "shooting", true),
    FG3_PCT("fg3_pct", "Three-point percentage", "3P%", StatKind.PERCENTAGE, "shooting", true),
    FTM("ftm", "Free throws made", "FTM", StatKind.COUNT, "shooting", true),
    FTA("fta", "Free throws attempted", "FTA", StatKind.COUNT, "shooting", true),
    FT_PCT("ft_pct", "Free throw percentage", "FT%", StatKind.PERCENTAGE, "shooting", true),
    EFG_PCT("efg_pct", "Effective field goal percentage", "eFG%", StatKind.PERCENTAGE, "shooting", true),
    TS_PCT("ts_pct", "True shooting percentage", "TS%", StatKind.PERCENTAGE, "shooting", true);

    private final StatFieldDescriptor descriptor;

    BbStatField(String key, String label, String abbreviation, StatKind kind, String group, boolean higherIsBetter) {
        this.descriptor = new StatFieldDescriptor(key, label, abbreviation, kind, group, true, higherIsBetter);
    }

    public String key() {
        return descriptor.key();
    }

    public StatFieldDescriptor descriptor() {
        return descriptor;
    }

    public static Optional<BbStatField> fromKey(String key) {
        return Arrays.stream(values()).filter(f -> f.key().equals(key)).findFirst();
    }

    static List<StatFieldDescriptor> descriptors() {
        return Arrays.stream(values()).map(BbStatField::descriptor).toList();
    }
}
