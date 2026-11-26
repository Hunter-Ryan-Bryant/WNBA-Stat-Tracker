package com.hunterbryant.wnbastats.importer;

import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Outcome of an import run: the league catalog plus one result per season attempted. */
public record ImportReport(List<String> catalogErrors, List<SeasonResult> seasons) {

    public ImportReport {
        catalogErrors = List.copyOf(catalogErrors);
        seasons = List.copyOf(seasons);
    }

    public boolean hasFailures() {
        return !catalogErrors.isEmpty() || seasons.stream().anyMatch(s -> s.status() == Status.FAILED);
    }

    public long count(Status status) {
        return seasons.stream().filter(s -> s.status() == status).count();
    }

    public enum Status { IMPORTED, SKIPPED, FAILED }

    /**
     * @param counts rows written per kind (teams, players, stints); empty unless imported
     * @param errors validation or database problems; empty unless failed
     */
    public record SeasonResult(String league, String season, Status status, Map<String, Integer> counts,
                               List<String> errors, Duration duration) {

        public SeasonResult {
            counts = Collections.unmodifiableMap(new LinkedHashMap<>(counts)); // keep insertion order for logs
            errors = List.copyOf(errors);
        }

        @Override
        public String toString() {
            return league + " " + season + ": " + status
                    + (counts.isEmpty() ? "" : " " + counts)
                    + " in " + duration.toMillis() + " ms";
        }
    }
}
