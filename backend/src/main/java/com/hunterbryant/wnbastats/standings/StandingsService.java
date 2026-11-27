package com.hunterbryant.wnbastats.standings;

import com.hunterbryant.wnbastats.league.Conference;
import com.hunterbryant.wnbastats.league.LeagueContext;
import com.hunterbryant.wnbastats.season.Season;
import com.hunterbryant.wnbastats.season.SeasonService;
import com.hunterbryant.wnbastats.season.SeasonType;
import com.hunterbryant.wnbastats.sport.StandingRow;
import com.hunterbryant.wnbastats.sport.StatFieldDescriptor;
import com.hunterbryant.wnbastats.sport.TeamRecordRow;
import com.hunterbryant.wnbastats.team.Team;
import com.hunterbryant.wnbastats.team.TeamSeasonRecord;
import com.hunterbryant.wnbastats.team.TeamSeasonRecordRepository;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Standings for any sport: the core groups teams (by conference, or the whole league when it has
 * none) and the sport module orders each group and computes its columns.
 */
@Service
@Transactional(readOnly = true)
public class StandingsService {

    public record TeamRef(String abbreviation, String city, String name) {
    }

    public record StandingsRow(int rank, TeamRef team, Map<String, Number> values) {
    }

    @Schema(description = "A conference, or the whole league for leagues without conferences (code null)")
    public record StandingsGroup(@Nullable String code, String name, List<StandingsRow> rows) {
    }

    public record Standings(String league, String season, SeasonType seasonType, List<StatFieldDescriptor> columns,
                            List<StandingsGroup> groups) {

        public Optional<Placement> placementOf(String abbreviation) {
            for (StandingsGroup group : groups) {
                for (StandingsRow row : group.rows()) {
                    if (row.team().abbreviation().equals(abbreviation)) {
                        return Optional.of(new Placement(group.code(), group.name(), row.rank(), row.values()));
                    }
                }
            }
            return Optional.empty();
        }
    }

    /** Where one team sits in the standings. */
    public record Placement(@Nullable String groupCode, String groupName, int rank, Map<String, Number> values) {
    }

    private static final String WHOLE_LEAGUE = "League";

    private final SeasonService seasons;
    private final TeamSeasonRecordRepository records;

    StandingsService(SeasonService seasons, TeamSeasonRecordRepository records) {
        this.seasons = seasons;
        this.records = records;
    }

    public Standings standings(LeagueContext league, String seasonLabel, SeasonType requestedType) {
        SeasonType seasonType = seasons.resolveType(league.league(), requestedType);
        Season season = seasons.resolve(league.league(), seasonLabel);
        List<TeamSeasonRecord> seasonRecords = records.findSeasonRecords(season, seasonType);

        // Group by conference code, in code order; teams without a conference form one group.
        Map<Optional<Conference>, List<TeamSeasonRecord>> byConference = seasonRecords.stream()
                .collect(Collectors.groupingBy(r -> Optional.ofNullable(r.getTeamSeason().getConference()),
                        LinkedHashMap::new, Collectors.toList()));
        List<Map.Entry<Optional<Conference>, List<TeamSeasonRecord>>> ordered = new ArrayList<>(byConference.entrySet());
        ordered.sort(Comparator.comparing(e -> e.getKey().map(Conference::getCode).orElse("~")));

        List<StandingsGroup> groups = new ArrayList<>();
        for (Map.Entry<Optional<Conference>, List<TeamSeasonRecord>> entry : ordered) {
            Map<String, Team> teams = new LinkedHashMap<>();
            List<TeamRecordRow> rows = new ArrayList<>();
            for (TeamSeasonRecord record : entry.getValue()) {
                Team team = record.getTeamSeason().getTeam();
                teams.put(team.getAbbreviation(), team);
                rows.add(new TeamRecordRow(team.getAbbreviation(), record.getWins(), record.getLosses(), record.getTies()));
            }
            List<StandingsRow> ranked = new ArrayList<>();
            for (StandingRow row : league.sport().rankStandings(rows)) {
                Team team = teams.get(row.team());
                ranked.add(new StandingsRow(row.rank(),
                        new TeamRef(team.getAbbreviation(), team.getCity(), team.getName()), row.values()));
            }
            Conference conference = entry.getKey().orElse(null);
            groups.add(new StandingsGroup(conference == null ? null : conference.getCode(),
                    conference == null ? WHOLE_LEAGUE : conference.getName(), ranked));
        }
        return new Standings(league.code(), season.getLabel(), seasonType, league.sport().standingsColumns(), groups);
    }
}
