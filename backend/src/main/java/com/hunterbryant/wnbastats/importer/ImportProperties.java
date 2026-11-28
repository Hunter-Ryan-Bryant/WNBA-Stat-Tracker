package com.hunterbryant.wnbastats.importer;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Startup/CLI import settings ({@code app.import.*}).
 *
 * @param enabled     run the import when the app starts
 * @param location    import root: {@code classpath:data/} (bundled in the jar) or {@code file:/path/}
 * @param leagues     league codes to import; empty means all leagues in {@code leagues.csv}
 * @param seasons     season labels to import; empty means every season directory found
 * @param force       re-import seasons even when their files are unchanged
 * @param exitAfter   exit once the import finishes (CLI mode); exit code 1 if anything failed
 * @param failOnError refuse to finish startup if any season failed validation
 * @param prune       after a complete, clean import of everything, delete leagues, seasons, teams
 *                    and players that the dataset no longer contains (see {@link DataPruner})
 */
@ConfigurationProperties("app.import")
public record ImportProperties(
        boolean enabled,
        @DefaultValue("classpath:data/") String location,
        @DefaultValue List<String> leagues,
        @DefaultValue List<String> seasons,
        boolean force,
        boolean exitAfter,
        @DefaultValue("true") boolean failOnError,
        boolean prune) {

    ImportOptions toOptions() {
        return new ImportOptions(location, new TreeSet<>(leagues), new TreeSet<>(seasons), force, prune);
    }

    /** What to import. Empty league/season sets mean "everything found". */
    public record ImportOptions(String location, Set<String> leagues, Set<String> seasons, boolean force,
                                boolean prune) {

        public ImportOptions {
            if (!location.endsWith("/")) {
                location = location + "/";
            }
            leagues = Set.copyOf(leagues);
            seasons = Set.copyOf(seasons);
        }

        public static ImportOptions everything(String location) {
            return new ImportOptions(location, Set.of(), Set.of(), false, false);
        }

        public ImportOptions forced() {
            return new ImportOptions(location, leagues, seasons, true, prune);
        }

        public ImportOptions pruning() {
            return new ImportOptions(location, leagues, seasons, force, true);
        }

        /** Pruning is only safe when the import looked at every league and season. */
        boolean importsEverything() {
            return leagues.isEmpty() && seasons.isEmpty();
        }

        boolean includesLeague(String code) {
            return leagues.isEmpty() || leagues.contains(code);
        }

        boolean includesSeason(String label) {
            return seasons.isEmpty() || seasons.contains(label);
        }
    }
}
