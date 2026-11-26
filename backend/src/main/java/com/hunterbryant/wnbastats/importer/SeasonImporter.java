package com.hunterbryant.wnbastats.importer;

import com.hunterbryant.wnbastats.common.csv.ValidationError;
import com.hunterbryant.wnbastats.common.csv.ValidationErrors;
import com.hunterbryant.wnbastats.importer.ImportReport.SeasonResult;
import com.hunterbryant.wnbastats.importer.ImportReport.Status;
import com.hunterbryant.wnbastats.importer.SeasonFilesParser.ParsedSeason;
import com.hunterbryant.wnbastats.importer.SeasonFilesParser.PlayerRow;
import com.hunterbryant.wnbastats.importer.SeasonFilesParser.StatRow;
import com.hunterbryant.wnbastats.importer.SeasonFilesParser.TeamRow;
import com.hunterbryant.wnbastats.league.Conference;
import com.hunterbryant.wnbastats.league.ConferenceRepository;
import com.hunterbryant.wnbastats.league.League;
import com.hunterbryant.wnbastats.player.Player;
import com.hunterbryant.wnbastats.player.PlayerRepository;
import com.hunterbryant.wnbastats.season.Season;
import com.hunterbryant.wnbastats.season.SeasonRepository;
import com.hunterbryant.wnbastats.season.SeasonType;
import com.hunterbryant.wnbastats.sport.SportModule;
import com.hunterbryant.wnbastats.sport.SportRegistry;
import com.hunterbryant.wnbastats.stint.PlayerStint;
import com.hunterbryant.wnbastats.stint.PlayerStintRepository;
import com.hunterbryant.wnbastats.team.Team;
import com.hunterbryant.wnbastats.team.TeamRepository;
import com.hunterbryant.wnbastats.team.TeamSeason;
import com.hunterbryant.wnbastats.team.TeamSeasonRecord;
import com.hunterbryant.wnbastats.team.TeamSeasonRecordRepository;
import com.hunterbryant.wnbastats.team.TeamSeasonRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.core.io.Resource;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Imports one league season. The whole season is validated before anything is written, then
 * replaced atomically in one transaction: teams, records and players are upserted by natural
 * key; the season's stints are deleted and re-inserted. A checksum of the four files lets
 * unchanged seasons be skipped.
 */
@Component
class SeasonImporter {

    private static final Logger log = LoggerFactory.getLogger(SeasonImporter.class);

    private final SportRegistry sports;
    private final SeasonRepository seasons;
    private final ConferenceRepository conferences;
    private final TeamRepository teams;
    private final TeamSeasonRepository teamSeasons;
    private final TeamSeasonRecordRepository records;
    private final PlayerRepository players;
    private final PlayerStintRepository stints;
    private final ImportRunRepository importRuns;
    private final TransactionTemplate tx;

    SeasonImporter(SportRegistry sports, SeasonRepository seasons, ConferenceRepository conferences,
                   TeamRepository teams, TeamSeasonRepository teamSeasons, TeamSeasonRecordRepository records,
                   PlayerRepository players, PlayerStintRepository stints, ImportRunRepository importRuns,
                   PlatformTransactionManager txManager) {
        this.sports = sports;
        this.seasons = seasons;
        this.conferences = conferences;
        this.teams = teams;
        this.teamSeasons = teamSeasons;
        this.records = records;
        this.players = players;
        this.stints = stints;
        this.importRuns = importRuns;
        this.tx = new TransactionTemplate(txManager);
    }

    SeasonResult importSeason(League league, String label, ImportSource source, boolean force) {
        Instant start = Instant.now();
        String directory = SeasonFilesParser.directory(league.getCode(), label);

        // 1. Load the files.
        ValidationErrors errors = new ValidationErrors();
        Map<String, byte[]> files = new LinkedHashMap<>();
        for (String name : SeasonFilesParser.FILES) {
            Optional<Resource> file = source.find(directory + name);
            if (file.isPresent()) {
                files.put(name, source.read(file.get()));
            } else {
                errors.addFileError(directory + name, "is missing");
            }
        }
        if (!errors.isEmpty()) {
            return failed(league, label, errors, start);
        }

        // 2. Skip if unchanged since the last successful import.
        String sha256 = checksum(files);
        if (!force && isUnchanged(league, label, sha256)) {
            return result(league, label, Status.SKIPPED, Map.of(), List.of(), start);
        }

        // 3. Parse and validate everything before writing anything.
        SportModule sport = sports.require(league.getSport());
        Set<String> conferenceCodes = conferences.findByLeagueOrderByCodeAsc(league).stream()
                .map(Conference::getCode).collect(Collectors.toSet());
        ParsedSeason parsed = new SeasonFilesParser(league, label, sport, conferenceCodes, errors).parse(files);
        if (!errors.isEmpty()) {
            return failed(league, label, errors, start);
        }

        // 4. Replace the season atomically.
        try {
            Map<String, Integer> counts = tx.execute(status -> write(league, parsed, sport, sha256));
            return result(league, label, Status.IMPORTED, counts, List.of(), start);
        } catch (DataAccessException e) {
            String cause = Objects.requireNonNullElse(NestedExceptionUtils.getMostSpecificCause(e).getMessage(),
                    e.getClass().getSimpleName());
            log.error("Import of {} {} rolled back", league.getCode(), label, e);
            return result(league, label, Status.FAILED, Map.of(), List.of("Database rejected the data: " + cause), start);
        }
    }

    private boolean isUnchanged(League league, String label, String sha256) {
        return seasons.findByLeagueAndLabel(league, label)
                .flatMap(season -> importRuns.findFirstByLeagueAndSeasonAndSeasonTypeOrderByImportedAtDescIdDesc(
                        league, season, SeasonType.REGULAR))
                .map(run -> run.getSha256().equals(sha256))
                .orElse(false);
    }

    private Map<String, Integer> write(League league, ParsedSeason parsed, SportModule sport, String sha256) {
        SeasonFilesParser.SeasonRow seasonRow = parsed.season();
        Season season = seasons.findByLeagueAndLabel(league, seasonRow.label())
                .orElseGet(() -> seasons.save(new Season(league, seasonRow.label(), seasonRow.startYear())));
        season.updateDetails(seasonRow.startYear(), seasonRow.gamesScheduledRegular());

        // Stints are replaced wholesale; their sport stat rows cascade in the database.
        int removedStints = stints.deleteBySeason(season);

        // Teams and their season entries.
        Map<String, Conference> conferenceByCode = conferences.findByLeagueOrderByCodeAsc(league).stream()
                .collect(Collectors.toMap(Conference::getCode, Function.identity()));
        Map<String, TeamSeason> teamSeasonByAbbreviation = new HashMap<>();
        for (TeamRow row : SeasonFilesParser.teamsByAbbreviation(parsed.teams()).values()) {
            Team team = teams.findByLeagueAndAbbreviation(league, row.abbreviation())
                    .orElseGet(() -> teams.save(new Team(league, row.abbreviation(), row.city(), row.name())));
            team.updateDetails(row.city(), row.name());
            Conference conference = row.conference() == null ? null : conferenceByCode.get(row.conference());
            TeamSeason teamSeason = teamSeasons.findByTeamAndSeason(team, season)
                    .orElseGet(() -> teamSeasons.save(new TeamSeason(team, season, conference)));
            teamSeason.assignConference(conference);
            teamSeasonByAbbreviation.put(row.abbreviation(), teamSeason);
        }
        int removedTeams = teamSeasons.deleteBySeasonAndTeamNotIn(season,
                teamSeasonByAbbreviation.values().stream().map(TeamSeason::getTeam).toList());

        for (TeamRow row : parsed.teams()) {
            TeamSeason teamSeason = teamSeasonByAbbreviation.get(row.abbreviation());
            records.findByTeamSeasonAndSeasonType(teamSeason, row.seasonType()).ifPresentOrElse(
                    record -> record.updateRecord(row.wins(), row.losses(), row.ties()),
                    () -> records.save(new TeamSeasonRecord(teamSeason, row.seasonType(), row.wins(), row.losses(),
                            row.ties())));
        }

        // Players are global: upsert by slug, never overwrite known bio values with blanks.
        Map<String, Player> playerBySlug = new HashMap<>();
        for (PlayerRow row : parsed.players()) {
            Player player = players.findBySlug(row.slug())
                    .orElseGet(() -> players.save(new Player(row.slug(), row.displayName())));
            mergeBio(player, row);
            playerBySlug.put(row.slug(), player);
        }

        for (StatRow row : parsed.stats()) {
            PlayerStint stint = stints.save(new PlayerStint(playerBySlug.get(row.slug()),
                    teamSeasonByAbbreviation.get(row.team()), row.seasonType(), row.stint(), row.position(),
                    row.games(), row.gamesStarted()));
            sport.saveStats(stint, row.stats());
        }

        Map<String, Integer> counts = new LinkedHashMap<>();
        counts.put("teams", teamSeasonByAbbreviation.size());
        counts.put("players", playerBySlug.size());
        counts.put("stints", parsed.stats().size());
        importRuns.save(new ImportRun(league, season, SeasonType.REGULAR, sha256, counts));

        if (removedTeams > 0 || removedStints > 0) {
            log.debug("{} {}: replaced {} stints, removed {} teams no longer listed",
                    league.getCode(), seasonRow.label(), removedStints, removedTeams);
        }
        return counts;
    }

    /** Non-blank incoming values win; blanks keep what another league's data already provided. */
    private static void mergeBio(Player player, PlayerRow row) {
        player.updateBio(
                coalesce(row.firstName(), player.getFirstName()),
                coalesce(row.lastName(), player.getLastName()),
                row.displayName(),
                coalesce(row.heightInches(), player.getHeightInches()),
                coalesce(row.birthDate(), player.getBirthDate()),
                coalesce(row.college(), player.getCollege()),
                coalesce(row.country(), player.getCountry()));
    }

    private static <T> T coalesce(T preferred, T fallback) {
        return preferred != null ? preferred : fallback;
    }

    /** SHA-256 over every file's name and bytes, in a fixed order. */
    static String checksum(Map<String, byte[]> files) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (String name : SeasonFilesParser.FILES) {
                digest.update(name.getBytes(StandardCharsets.UTF_8));
                digest.update((byte) 0);
                digest.update(files.get(name));
                digest.update((byte) 0);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static SeasonResult failed(League league, String label, ValidationErrors errors, Instant start) {
        return result(league, label, Status.FAILED, Map.of(),
                errors.asList().stream().map(ValidationError::toString).toList(), start);
    }

    private static SeasonResult result(League league, String label, Status status, Map<String, Integer> counts,
                                       List<String> errors, Instant start) {
        return new SeasonResult(league.getCode(), label, status, counts, errors, Duration.between(start, Instant.now()));
    }
}
