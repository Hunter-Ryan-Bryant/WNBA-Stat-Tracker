package com.hunterbryant.wnbastats.importer;

import com.hunterbryant.wnbastats.common.csv.CsvFile;
import com.hunterbryant.wnbastats.common.csv.CsvRow;
import com.hunterbryant.wnbastats.common.csv.ValidationErrors;
import com.hunterbryant.wnbastats.league.Conference;
import com.hunterbryant.wnbastats.league.ConferenceRepository;
import com.hunterbryant.wnbastats.league.League;
import com.hunterbryant.wnbastats.league.LeagueRepository;
import com.hunterbryant.wnbastats.season.SeasonType;
import com.hunterbryant.wnbastats.sport.SportRegistry;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Imports {@code leagues.csv} and each league's optional {@code conferences.csv}. Leagues and
 * conferences are upserted by code and never deleted, since historical data references them.
 */
@Component
class LeagueCatalogImporter {

    static final String LEAGUES_FILE = "leagues.csv";
    private static final List<String> LEAGUE_COLUMNS = List.of("code", "name", "sport");
    private static final List<String> CONFERENCE_COLUMNS = List.of("code", "name");

    record ConferenceRow(String code, String name) {
    }

    /** Matches the attribution columns in V4__league_attribution.sql. */
    static final int ATTRIBUTION_MAX = 300;

    record LeagueRow(String code, String name, String sport, String country, Set<SeasonType> seasonTypes,
                     boolean isDefault, String attribution, String attributionUrl, List<ConferenceRow> conferences) {
    }

    private final LeagueRepository leagues;
    private final ConferenceRepository conferences;
    private final SportRegistry sports;
    private final TransactionTemplate tx;

    LeagueCatalogImporter(LeagueRepository leagues, ConferenceRepository conferences, SportRegistry sports,
                          PlatformTransactionManager txManager) {
        this.leagues = leagues;
        this.conferences = conferences;
        this.sports = sports;
        this.tx = new TransactionTemplate(txManager);
    }

    /** Validates then upserts the catalog; throws without writing anything if any row is invalid. */
    List<League> importCatalog(ImportSource source) {
        ValidationErrors errors = new ValidationErrors();
        List<LeagueRow> rows = parse(source, errors);
        if (!errors.isEmpty()) {
            throw new ImportValidationException("League catalog", errors);
        }
        return tx.execute(status -> write(rows));
    }

    private List<LeagueRow> parse(ImportSource source, ValidationErrors errors) {
        Resource file = source.find(LEAGUES_FILE).orElse(null);
        if (file == null) {
            errors.addFileError(LEAGUES_FILE, "not found under " + source.location());
            return List.of();
        }
        CsvFile csv = readCsv(source, file, LEAGUES_FILE, LEAGUE_COLUMNS, errors);

        List<LeagueRow> result = new ArrayList<>();
        Set<String> codes = new HashSet<>();
        List<CsvRow> defaults = new ArrayList<>();
        for (CsvRow row : csv.rows()) {
            String code = row.requiredString("code");
            String name = row.requiredString("name");
            String sport = row.requiredString("sport");
            String country = row.optionalString("country");
            boolean isDefault = row.optionalBoolean("is_default", false);
            Set<SeasonType> seasonTypes = parseSeasonTypes(row);
            String attribution = row.optionalString("attribution");
            String attributionUrl = row.optionalString("attribution_url");
            if (attribution != null && attribution.length() > ATTRIBUTION_MAX) {
                row.error("attribution", "must be at most " + ATTRIBUTION_MAX + " characters");
            }
            if (attributionUrl != null && !attributionUrl.matches("^https?://\\S+$")) {
                row.error("attribution_url", "must be an http(s) URL, got '" + attributionUrl + "'");
            } else if (attributionUrl != null && attributionUrl.length() > ATTRIBUTION_MAX) {
                row.error("attribution_url", "must be at most " + ATTRIBUTION_MAX + " characters");
            }

            if (code != null) {
                if (!ImportRules.SLUG.matcher(code).matches()) {
                    row.error("code", "must be lowercase letters/digits separated by hyphens, got '" + code + "'");
                } else if (!codes.add(code)) {
                    row.error("code", "duplicate league code '" + code + "'");
                }
            }
            if (sport != null && !sports.supports(sport)) {
                row.error("sport", "no sport module for '" + sport + "' (registered: " + sports.sportCodes() + ")");
            }
            if (isDefault) {
                defaults.add(row);
            }
            List<ConferenceRow> leagueConferences =
                    code == null ? List.of() : parseConferences(source, code, errors);
            result.add(new LeagueRow(code, name, sport, country, seasonTypes, isDefault, attribution, attributionUrl,
                    leagueConferences));
        }
        if (csv.rows().isEmpty() && errors.isEmpty()) {
            errors.addFileError(LEAGUES_FILE, "lists no leagues");
        }
        if (defaults.size() > 1) {
            defaults.forEach(row -> row.error("is_default", "only one league may be the default"));
        }
        return result;
    }

    private static Set<SeasonType> parseSeasonTypes(CsvRow row) {
        String value = row.optionalString("season_types");
        if (value == null) {
            return EnumSet.of(SeasonType.REGULAR);
        }
        Set<SeasonType> types = EnumSet.noneOf(SeasonType.class);
        for (String part : value.split("\\|")) {
            if (!part.isBlank()) {
                SeasonType type = ImportRules.parseSeasonType(row, "season_types", part);
                if (type != null) {
                    types.add(type);
                }
            }
        }
        if (types.isEmpty()) {
            row.error("season_types", "must list at least one season type, e.g. REGULAR");
        }
        return types;
    }

    private List<ConferenceRow> parseConferences(ImportSource source, String leagueCode, ValidationErrors errors) {
        String name = leagueCode + "/conferences.csv";
        Resource file = source.find(name).orElse(null);
        if (file == null) {
            return List.of();
        }
        CsvFile csv = readCsv(source, file, name, CONFERENCE_COLUMNS, errors);
        List<ConferenceRow> result = new ArrayList<>();
        Set<String> codes = new HashSet<>();
        for (CsvRow row : csv.rows()) {
            String code = row.requiredString("code");
            String conferenceName = row.requiredString("name");
            if (code != null && !ImportRules.TEAM_CODE.matcher(code).matches()) {
                row.error("code", "must be 2-8 uppercase letters or digits, got '" + code + "'");
            } else if (code != null && !codes.add(code)) {
                row.error("code", "duplicate conference code '" + code + "'");
            }
            result.add(new ConferenceRow(code, conferenceName));
        }
        return result;
    }

    private List<League> write(List<LeagueRow> rows) {
        // Clear any existing default first so the "single default" unique index never trips
        // mid-flush when the default moves from one league to another.
        if (rows.stream().anyMatch(LeagueRow::isDefault)) {
            leagues.findByDefaultLeagueTrue().ifPresent(current -> {
                current.markDefault(false);
                leagues.flush();
            });
        }
        List<League> result = new ArrayList<>();
        for (LeagueRow row : rows) {
            League league = leagues.findByCode(row.code())
                    .orElseGet(() -> new League(row.code(), row.name(), row.sport()));
            league.updateDetails(row.name(), row.sport(), row.country(), row.isDefault(), row.seasonTypes());
            league.updateAttribution(row.attribution(), row.attributionUrl());
            league = leagues.save(league);
            for (ConferenceRow conferenceRow : row.conferences()) {
                League owner = league;
                Conference conference = conferences.findByLeagueAndCode(owner, conferenceRow.code())
                        .orElseGet(() -> conferences.save(new Conference(owner, conferenceRow.code(), conferenceRow.name())));
                conference.rename(conferenceRow.name());
            }
            result.add(league);
        }
        return result;
    }

    static CsvFile readCsv(ImportSource source, Resource file, String name, List<String> requiredColumns,
                           ValidationErrors errors) {
        try {
            return CsvFile.read(new ByteArrayInputStream(source.read(file)), name, requiredColumns, errors);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + name, e);
        }
    }
}
