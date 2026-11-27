package com.hunterbryant.wnbastats.season;

import com.hunterbryant.wnbastats.common.web.BadRequestException;
import com.hunterbryant.wnbastats.common.web.NotFoundException;
import com.hunterbryant.wnbastats.league.League;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Resolves the season and season type a request refers to. Every endpoint goes through here, so
 * defaults ("latest season", "regular season") and support checks live in one place.
 */
@Service
@Transactional(readOnly = true)
public class SeasonService {

    /** First and last season a league has data for, e.g. 2022–2026; null fields if none. */
    public record Coverage(@Nullable String fromSeason, @Nullable String toSeason) {
    }

    private final SeasonRepository seasons;

    SeasonService(SeasonRepository seasons) {
        this.seasons = seasons;
    }

    /** The season with this label, or the league's latest season when {@code label} is null. */
    public Season resolve(League league, String label) {
        if (label == null || label.isBlank()) {
            return seasons.findFirstByLeagueOrderByStartYearDesc(league)
                    .orElseThrow(() -> new NotFoundException("season", league.getCode() + " has no seasons"));
        }
        return seasons.findByLeagueAndLabel(league, label)
                .orElseThrow(() -> new NotFoundException("season", label));
    }

    /**
     * The requested season type (default REGULAR), which the league must have data for. This is
     * the single gate for playoffs: once a league lists PLAYOFFS, every endpoint serves it.
     */
    public SeasonType resolveType(League league, SeasonType requested) {
        SeasonType type = requested == null ? SeasonType.REGULAR : requested;
        if (!league.supports(type)) {
            throw new BadRequestException("seasonType",
                    "Season type " + type + " is not available for " + league.getName()
                            + " (available: " + league.getSeasonTypes() + ")");
        }
        return type;
    }

    /** Newest first. */
    public List<Season> seasons(League league) {
        return seasons.findByLeagueOrderByStartYearDesc(league);
    }

    public Coverage coverage(League league) {
        List<Season> all = seasons(league);
        return all.isEmpty() ? new Coverage(null, null)
                : new Coverage(all.getLast().getLabel(), all.getFirst().getLabel());
    }
}
