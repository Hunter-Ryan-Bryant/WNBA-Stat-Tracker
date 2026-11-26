package com.hunterbryant.wnbastats.sport.basketball;

import com.hunterbryant.wnbastats.season.SeasonType;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.MappedSuperclass;
import java.math.BigDecimal;

/**
 * Columns shared by the three basketball stat views (stint, season, career). Column names follow
 * the default camelCase-to-snake_case mapping, e.g. {@code fg3Pct} maps to {@code fg3_pct}.
 * Read-only: subclasses are {@code @Immutable} view entities.
 */
@MappedSuperclass
abstract class BbStatLineColumns {

    private Long playerId;
    private String playerSlug;
    private String playerName;
    private Long leagueId;

    @Enumerated(EnumType.STRING)
    private SeasonType seasonType;

    /** Team abbreviations joined with "/" in stint order. */
    private String teams;
    private Integer teamCount;
    private String position;

    private Integer games;
    private Integer gamesStarted;
    private BigDecimal minutes;
    private Integer points;
    private Integer oreb;
    private Integer dreb;
    private Integer rebounds;
    private Integer assists;
    private Integer steals;
    private Integer blocks;
    private Integer turnovers;
    private Integer fouls;
    private Integer fgm;
    private Integer fga;
    private Integer fg3m;
    private Integer fg3a;
    private Integer ftm;
    private Integer fta;
    /** Most games any team played in the covered season(s); qualifiers scale to it. */
    private Integer maxGames;

    private BigDecimal mpg;
    private BigDecimal ppg;
    private BigDecimal rpg;
    private BigDecimal orpg;
    private BigDecimal drpg;
    private BigDecimal apg;
    private BigDecimal spg;
    private BigDecimal bpg;
    private BigDecimal topg;
    private BigDecimal fgPct;
    private BigDecimal fg3Pct;
    private BigDecimal ftPct;
    private BigDecimal efgPct;
    private BigDecimal tsPct;

    /** Season label, or null for career lines. */
    abstract String seasonLabel();

    /** Seasons summed into this line (career lines only), else null. */
    Integer seasonsPlayed() {
        return null;
    }

    Long getPlayerId() { return playerId; }
    String getPlayerSlug() { return playerSlug; }
    String getPlayerName() { return playerName; }
    Long getLeagueId() { return leagueId; }
    SeasonType getSeasonType() { return seasonType; }
    String getTeams() { return teams; }
    Integer getTeamCount() { return teamCount; }
    String getPosition() { return position; }
    Integer getGames() { return games; }
    Integer getGamesStarted() { return gamesStarted; }
    BigDecimal getMinutes() { return minutes; }
    Integer getPoints() { return points; }
    Integer getOreb() { return oreb; }
    Integer getDreb() { return dreb; }
    Integer getRebounds() { return rebounds; }
    Integer getAssists() { return assists; }
    Integer getSteals() { return steals; }
    Integer getBlocks() { return blocks; }
    Integer getTurnovers() { return turnovers; }
    Integer getFouls() { return fouls; }
    Integer getFgm() { return fgm; }
    Integer getFga() { return fga; }
    Integer getFg3m() { return fg3m; }
    Integer getFg3a() { return fg3a; }
    Integer getFtm() { return ftm; }
    Integer getFta() { return fta; }
    Integer getMaxGames() { return maxGames; }
    BigDecimal getMpg() { return mpg; }
    BigDecimal getPpg() { return ppg; }
    BigDecimal getRpg() { return rpg; }
    BigDecimal getOrpg() { return orpg; }
    BigDecimal getDrpg() { return drpg; }
    BigDecimal getApg() { return apg; }
    BigDecimal getSpg() { return spg; }
    BigDecimal getBpg() { return bpg; }
    BigDecimal getTopg() { return topg; }
    BigDecimal getFgPct() { return fgPct; }
    BigDecimal getFg3Pct() { return fg3Pct; }
    BigDecimal getFtPct() { return ftPct; }
    BigDecimal getEfgPct() { return efgPct; }
    BigDecimal getTsPct() { return tsPct; }
}
