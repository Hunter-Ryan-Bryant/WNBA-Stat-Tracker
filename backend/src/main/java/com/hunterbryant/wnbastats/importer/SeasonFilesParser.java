package com.hunterbryant.wnbastats.importer;

import com.hunterbryant.wnbastats.common.csv.CsvFile;
import com.hunterbryant.wnbastats.common.csv.CsvRow;
import com.hunterbryant.wnbastats.common.csv.ValidationErrors;
import com.hunterbryant.wnbastats.league.League;
import com.hunterbryant.wnbastats.season.SeasonType;
import com.hunterbryant.wnbastats.sport.SportModule;
import com.hunterbryant.wnbastats.sport.SportStats;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Parses and cross-validates one season's four files. Pure: reads bytes, returns rows, records
 * every problem in {@link ValidationErrors}; never touches the database.
 */
final class SeasonFilesParser {

    static final String SEASON_FILE = "season.csv";
    static final String TEAMS_FILE = "teams.csv";
    static final String PLAYERS_FILE = "players.csv";
    static final String STATS_FILE = "player_stats.csv";
    static final List<String> FILES = List.of(SEASON_FILE, TEAMS_FILE, PLAYERS_FILE, STATS_FILE);

    private static final int MIN_HEIGHT_IN = 48;
    private static final int MAX_HEIGHT_IN = 100;

    record SeasonRow(String label, int startYear, Integer gamesScheduledRegular) {
    }

    record TeamRow(String abbreviation, String city, String name, String conference, SeasonType seasonType,
                   int wins, int losses, Integer ties) {
    }

    record PlayerRow(String slug, String firstName, String lastName, String displayName, Integer heightInches,
                     LocalDate birthDate, String college, String country) {
    }

    record StatRow(String slug, String team, SeasonType seasonType, int stint, String position, int games,
                   Integer gamesStarted, SportStats stats) {
    }

    record ParsedSeason(SeasonRow season, List<TeamRow> teams, List<PlayerRow> players, List<StatRow> stats) {
    }

    private final League league;
    private final String label;
    private final String directory;
    private final SportModule sport;
    private final Set<String> conferenceCodes;
    private final ValidationErrors errors;

    SeasonFilesParser(League league, String label, SportModule sport, Set<String> conferenceCodes,
                      ValidationErrors errors) {
        this.league = league;
        this.label = label;
        this.directory = league.getCode() + "/seasons/" + label + "/";
        this.sport = sport;
        this.conferenceCodes = conferenceCodes;
        this.errors = errors;
    }

    static String directory(String leagueCode, String label) {
        return leagueCode + "/seasons/" + label + "/";
    }

    /** @param files contents keyed by bare file name ({@code teams.csv}, ...) */
    ParsedSeason parse(Map<String, byte[]> files) {
        SeasonRow season = parseSeason(read(files, SEASON_FILE, List.of("label", "start_year")));
        List<TeamRow> teams = parseTeams(read(files, TEAMS_FILE, List.of("team", "city", "name", "wins", "losses")),
                season);
        List<PlayerRow> players = parsePlayers(read(files, PLAYERS_FILE, List.of("player_id", "display_name")));
        List<String> statColumns = Stream.concat(Stream.of("player_id", "team", "g"), sport.statColumns().stream())
                .toList();
        List<StatRow> stats = parseStats(read(files, STATS_FILE, statColumns), teams, players);
        return new ParsedSeason(season, teams, players, stats);
    }

    private CsvFile read(Map<String, byte[]> files, String name, List<String> requiredColumns) {
        try {
            return CsvFile.read(new ByteArrayInputStream(files.get(name)), directory + name, requiredColumns, errors);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + directory + name, e);
        }
    }

    private SeasonRow parseSeason(CsvFile csv) {
        if (csv.rows().size() != 1) {
            // A file with missing columns already has errors and yields no rows; don't pile on.
            if (csv.columns().containsAll(List.of("label", "start_year"))) {
                errors.addFileError(csv.name(), "must contain exactly one row, found " + csv.rows().size());
            }
            return new SeasonRow(label, 0, null);
        }
        CsvRow row = csv.rows().getFirst();
        String rowLabel = row.requiredString("label");
        if (rowLabel != null && !rowLabel.equals(label)) {
            row.error("label", "is '" + rowLabel + "' but the directory is '" + label + "'");
        }
        int startYear = row.requiredInt("start_year");
        if (startYear != 0 && (startYear < 1850 || startYear > 2200)) {
            row.error("start_year", "is out of range: " + startYear);
        }
        Integer scheduled = row.optionalInt("games_scheduled_regular");
        if (scheduled != null && scheduled <= 0) {
            row.error("games_scheduled_regular", "must be > 0");
        }
        return new SeasonRow(label, startYear, scheduled);
    }

    private List<TeamRow> parseTeams(CsvFile csv, SeasonRow season) {
        List<TeamRow> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (CsvRow row : csv.rows()) {
            String abbreviation = row.requiredString("team");
            String city = row.requiredString("city");
            String name = row.requiredString("name");
            String conference = row.optionalString("conference");
            SeasonType seasonType = ImportRules.seasonTypeFor(row, league);
            int wins = row.requiredNonNegativeInt("wins");
            int losses = row.requiredNonNegativeInt("losses");
            Integer ties = row.optionalInt("ties");

            if (abbreviation != null && !ImportRules.TEAM_CODE.matcher(abbreviation).matches()) {
                row.error("team", "must be 2-8 uppercase letters or digits, got '" + abbreviation + "'");
            }
            if (abbreviation != null && seasonType != null && !seen.add(abbreviation + "|" + seasonType)) {
                row.error("team", "duplicate row for " + abbreviation + " (" + seasonType + ")");
            }
            if (conference != null && !conferenceCodes.contains(conference)) {
                row.error("conference", "unknown conference '" + conference + "' (league " + league.getCode()
                        + " has " + (conferenceCodes.isEmpty() ? "none" : conferenceCodes) + ")");
            } else if (conference == null && !conferenceCodes.isEmpty()) {
                row.error("conference", "is required: league " + league.getCode() + " has conferences " + conferenceCodes);
            }
            if (ties != null && ties < 0) {
                row.error("ties", "must be >= 0");
            }
            int played = wins + losses + (ties == null ? 0 : ties);
            if (seasonType == SeasonType.REGULAR && season.gamesScheduledRegular() != null
                    && played > season.gamesScheduledRegular()) {
                row.error("wins", "record has " + played + " games but the season schedules "
                        + season.gamesScheduledRegular());
            }
            result.add(new TeamRow(abbreviation, city, name, conference, seasonType, wins, losses, ties));
        }
        if (result.isEmpty() && csv.columns().containsAll(List.of("team", "city", "name", "wins", "losses"))) {
            errors.addFileError(csv.name(), "lists no teams");
        }
        return result;
    }

    private List<PlayerRow> parsePlayers(CsvFile csv) {
        List<PlayerRow> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (CsvRow row : csv.rows()) {
            String slug = row.requiredString("player_id");
            String displayName = row.requiredString("display_name");
            Integer height = row.optionalInt("height_in");
            LocalDate birthDate = row.optionalDate("birth_date");

            if (slug != null && !ImportRules.SLUG.matcher(slug).matches()) {
                row.error("player_id", "must be a lowercase slug like 'jane-doe', got '" + slug + "'");
            } else if (slug != null && !seen.add(slug)) {
                row.error("player_id", "duplicate player '" + slug + "'");
            }
            if (height != null && (height < MIN_HEIGHT_IN || height > MAX_HEIGHT_IN)) {
                row.error("height_in", "must be between " + MIN_HEIGHT_IN + " and " + MAX_HEIGHT_IN + " inches");
            }
            result.add(new PlayerRow(slug, row.optionalString("first_name"), row.optionalString("last_name"),
                    displayName, height, birthDate, row.optionalString("college"), row.optionalString("country")));
        }
        return result;
    }

    private List<StatRow> parseStats(CsvFile csv, List<TeamRow> teams, List<PlayerRow> players) {
        Set<String> teamKeys = new HashSet<>();
        teams.forEach(t -> teamKeys.add(t.abbreviation() + "|" + t.seasonType()));
        Set<String> slugs = new HashSet<>();
        players.forEach(p -> slugs.add(p.slug()));

        List<StatRow> result = new ArrayList<>();
        Map<String, CsvRow> stintKeys = new HashMap<>();
        for (CsvRow row : csv.rows()) {
            String slug = row.requiredString("player_id");
            String team = row.requiredString("team");
            SeasonType seasonType = ImportRules.seasonTypeFor(row, league);
            Integer stintValue = row.optionalInt("stint");
            int stint = stintValue == null ? 1 : stintValue;
            String position = row.optionalString("position");
            int games = row.requiredNonNegativeInt("g");
            Integer gamesStarted = row.optionalInt("gs");
            SportStats stats = sport.parseStats(row, games);

            if (slug != null && !slugs.contains(slug)) {
                row.error("player_id", "'" + slug + "' is not listed in " + PLAYERS_FILE);
            }
            if ("TOT".equalsIgnoreCase(team)) {
                row.error("team", "season-total (TOT) rows are not allowed; give one row per team stint");
            } else if (team != null && seasonType != null && !teamKeys.contains(team + "|" + seasonType)) {
                row.error("team", "'" + team + "' is not listed in " + TEAMS_FILE + " for " + seasonType);
            }
            if (stint < 1) {
                row.error("stint", "must be >= 1");
            }
            if (position != null && !sport.positions().contains(position)) {
                row.error("position", "unknown " + sport.displayName().toLowerCase() + " position '" + position
                        + "' (expected one of " + sport.positions() + ")");
            }
            if (gamesStarted != null && (gamesStarted < 0 || gamesStarted > games)) {
                row.error("gs", "must be between 0 and g (" + games + ")");
            }
            if (slug != null && seasonType != null) {
                CsvRow previous = stintKeys.putIfAbsent(slug + "|" + seasonType + "|" + stint, row);
                if (previous != null) {
                    row.error("stint", "duplicate stint " + stint + " for '" + slug + "' (also on line "
                            + previous.line() + "); number a traded player's stints 1, 2, ...");
                }
            }
            result.add(new StatRow(slug, team, seasonType, stint, position, games, gamesStarted, stats));
        }
        return result;
    }

    /** Distinct teams in file order (a team may have one row per season type). */
    static Map<String, TeamRow> teamsByAbbreviation(List<TeamRow> teams) {
        Map<String, TeamRow> result = new LinkedHashMap<>();
        teams.forEach(t -> result.putIfAbsent(t.abbreviation(), t));
        return result;
    }
}
