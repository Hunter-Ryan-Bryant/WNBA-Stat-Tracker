package com.hunterbryant.wnbastats.importer;

import com.hunterbryant.wnbastats.common.csv.CsvRow;
import com.hunterbryant.wnbastats.league.League;
import com.hunterbryant.wnbastats.season.SeasonType;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Validation rules shared by the league catalog and season importers. */
final class ImportRules {

    /** Lowercase words joined by hyphens: league codes and player slugs. */
    static final Pattern SLUG = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");

    /** Team abbreviations: 2-8 uppercase letters or digits. */
    static final Pattern TEAM_CODE = Pattern.compile("^[A-Z0-9]{2,8}$");

    /**
     * Season types the importer accepts. The schema already supports playoffs; enabling them is
     * a matter of adding PLAYOFFS here (and to a league's season_types) once the read API
     * handles them.
     */
    static final Set<SeasonType> SUPPORTED_SEASON_TYPES = EnumSet.of(SeasonType.REGULAR);

    private ImportRules() {
    }

    /** Parses a single season type value; records an error and returns null if invalid. */
    static SeasonType parseSeasonType(CsvRow row, String column, String value) {
        SeasonType type;
        try {
            type = SeasonType.valueOf(value.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            row.error(column, "unknown season type '" + value + "' (expected one of " + Set.of(SeasonType.values()) + ")");
            return null;
        }
        if (!SUPPORTED_SEASON_TYPES.contains(type)) {
            row.error(column, "season type " + type + " is not supported yet");
            return null;
        }
        return type;
    }

    /** The row's season_type (default REGULAR), which must be one the league supports. */
    static SeasonType seasonTypeFor(CsvRow row, League league) {
        String value = row.optionalString("season_type");
        if (value == null) {
            return SeasonType.REGULAR;
        }
        SeasonType type = parseSeasonType(row, "season_type", value);
        if (type != null && !league.supports(type)) {
            row.error("season_type", "league " + league.getCode() + " does not list season type " + type);
            return null;
        }
        return type;
    }
}
