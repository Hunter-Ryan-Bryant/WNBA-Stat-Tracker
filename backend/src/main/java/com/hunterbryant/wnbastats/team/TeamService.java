package com.hunterbryant.wnbastats.team;

import com.hunterbryant.wnbastats.common.web.NotFoundException;
import com.hunterbryant.wnbastats.league.Conference;
import com.hunterbryant.wnbastats.league.LeagueContext;
import com.hunterbryant.wnbastats.season.Season;
import com.hunterbryant.wnbastats.season.SeasonService;
import com.hunterbryant.wnbastats.season.SeasonType;
import com.hunterbryant.wnbastats.sport.StatQuery;
import com.hunterbryant.wnbastats.sport.StatScope;
import com.hunterbryant.wnbastats.standings.StandingsService;
import com.hunterbryant.wnbastats.stats.StatLineDtos.StatLine;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TeamService {

    public record TeamSummary(String abbreviation, String city, String name, String fullName,
                              @Nullable String conference, @Nullable String conferenceName, int wins, int losses,
                              @Nullable Integer ties) {
    }

    public record TeamDetail(String abbreviation, String city, String name, String fullName, String season,
                             SeasonType seasonType, @Nullable String conference, @Nullable String conferenceName, int wins,
                             int losses, @Nullable Integer ties,
                             @Schema(description = "Position in the standings group, with the sport's standings values")
                             StandingsService.@Nullable Placement standing) {
    }

    public record TeamSeasonSummary(String season, @Nullable String conference, @Nullable String conferenceName,
                                    int wins, int losses, @Nullable Integer ties) {
    }

    /** Large enough for any roster; rosters are not paginated. */
    private static final int ROSTER_LIMIT = 100;

    private final SeasonService seasons;
    private final TeamRepository teams;
    private final TeamSeasonRecordRepository records;
    private final StandingsService standings;

    TeamService(SeasonService seasons, TeamRepository teams, TeamSeasonRecordRepository records,
                StandingsService standings) {
        this.seasons = seasons;
        this.teams = teams;
        this.records = records;
        this.standings = standings;
    }

    public List<TeamSummary> teams(LeagueContext league, String seasonLabel, SeasonType requestedType) {
        SeasonType seasonType = seasons.resolveType(league.league(), requestedType);
        Season season = seasons.resolve(league.league(), seasonLabel);
        return records.findSeasonRecords(season, seasonType).stream().map(TeamService::toSummary).toList();
    }

    public TeamDetail team(LeagueContext league, String abbreviation, String seasonLabel, SeasonType requestedType) {
        SeasonType seasonType = seasons.resolveType(league.league(), requestedType);
        Season season = seasons.resolve(league.league(), seasonLabel);
        TeamSeasonRecord record = recordFor(league, abbreviation, season, seasonType);
        TeamSummary summary = toSummary(record);
        StandingsService.Placement placement = standings.standings(league, season.getLabel(), seasonType)
                .placementOf(abbreviation).orElse(null);
        return new TeamDetail(summary.abbreviation(), summary.city(), summary.name(), summary.fullName(),
                season.getLabel(), seasonType, summary.conference(), summary.conferenceName(), summary.wins(),
                summary.losses(), summary.ties(), placement);
    }

    public List<StatLine> roster(LeagueContext league, String abbreviation, String seasonLabel,
                                 SeasonType requestedType) {
        SeasonType seasonType = seasons.resolveType(league.league(), requestedType);
        Season season = seasons.resolve(league.league(), seasonLabel);
        recordFor(league, abbreviation, season, seasonType); // 404 if the team didn't play that season
        StatQuery query = new StatQuery(league.leagueId(), season.getId(), seasonType, StatScope.SEASON,
                abbreviation, null, false, null, league.sport().defaultSortKey(), false, 0, ROSTER_LIMIT);
        return league.sport().queryStatLines(query).lines().stream().map(StatLine::of).toList();
    }

    public List<TeamSeasonSummary> history(LeagueContext league, String abbreviation, SeasonType requestedType) {
        SeasonType seasonType = seasons.resolveType(league.league(), requestedType);
        Team team = requireTeam(league, abbreviation);
        return records.findTeamHistory(team, seasonType).stream()
                .map(r -> {
                    Conference conference = r.getTeamSeason().getConference();
                    return new TeamSeasonSummary(r.getTeamSeason().getSeason().getLabel(),
                            conference == null ? null : conference.getCode(),
                            conference == null ? null : conference.getName(), r.getWins(), r.getLosses(), r.getTies());
                })
                .toList();
    }

    private Team requireTeam(LeagueContext league, String abbreviation) {
        return teams.findByLeagueAndAbbreviation(league.league(), abbreviation)
                .orElseThrow(() -> new NotFoundException("team", abbreviation));
    }

    private TeamSeasonRecord recordFor(LeagueContext league, String abbreviation, Season season, SeasonType seasonType) {
        requireTeam(league, abbreviation);
        return records.findSeasonRecords(season, seasonType).stream()
                .filter(r -> r.getTeamSeason().getTeam().getAbbreviation().equals(abbreviation))
                .findFirst()
                .orElseThrow(() -> new NotFoundException("team season", abbreviation + " " + season.getLabel()));
    }

    private static TeamSummary toSummary(TeamSeasonRecord record) {
        Team team = record.getTeamSeason().getTeam();
        Conference conference = record.getTeamSeason().getConference();
        return new TeamSummary(team.getAbbreviation(), team.getCity(), team.getName(), team.getFullName(),
                conference == null ? null : conference.getCode(), conference == null ? null : conference.getName(),
                record.getWins(), record.getLosses(), record.getTies());
    }
}
