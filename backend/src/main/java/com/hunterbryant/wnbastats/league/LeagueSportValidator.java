package com.hunterbryant.wnbastats.league;

import com.hunterbryant.wnbastats.sport.SportRegistry;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Fails startup if any stored league references a sport with no registered module, so a
 * misconfigured deploy is caught immediately rather than on the first request. Runs before the
 * importer, which validates the leagues it is about to write itself.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class LeagueSportValidator implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LeagueSportValidator.class);

    private final LeagueRepository leagues;
    private final SportRegistry sports;

    LeagueSportValidator(LeagueRepository leagues, SportRegistry sports) {
        this.leagues = leagues;
        this.sports = sports;
    }

    @Override
    public void run(ApplicationArguments args) {
        List<String> unsupported = leagues.findAll().stream()
                .filter(league -> !sports.supports(league.getSport()))
                .map(league -> league.getCode() + " (sport '" + league.getSport() + "')")
                .toList();
        if (!unsupported.isEmpty()) {
            throw new IllegalStateException(
                    "Leagues reference sports with no registered module: " + unsupported
                            + "; registered sports: " + sports.sportCodes());
        }
        log.info("Sport modules registered: {}", sports.sportCodes());
    }
}
