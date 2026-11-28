package com.hunterbryant.wnbastats.importer;

import com.hunterbryant.wnbastats.common.csv.ValidationError;
import com.hunterbryant.wnbastats.importer.ImportProperties.ImportOptions;
import com.hunterbryant.wnbastats.importer.ImportReport.SeasonResult;
import com.hunterbryant.wnbastats.league.League;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.support.ResourcePatternResolver;
import org.springframework.stereotype.Service;

/**
 * Imports the league catalog, then every selected season of every selected league. Each season
 * succeeds or fails on its own; a bad catalog stops the run before any season is touched.
 */
@Service
public class DataImporter {

    private static final Logger log = LoggerFactory.getLogger(DataImporter.class);

    private final LeagueCatalogImporter catalogImporter;
    private final SeasonImporter seasonImporter;
    private final DataPruner pruner;
    private final ResourcePatternResolver resolver;

    DataImporter(LeagueCatalogImporter catalogImporter, SeasonImporter seasonImporter, DataPruner pruner,
                 ResourcePatternResolver resolver) {
        this.catalogImporter = catalogImporter;
        this.seasonImporter = seasonImporter;
        this.pruner = pruner;
        this.resolver = resolver;
    }

    public ImportReport importAll(ImportOptions options) {
        ImportSource source = new ImportSource(options.location(), resolver);
        log.info("Importing from {}{}", source.location(), options.force() ? " (forced)" : "");

        List<League> leagues;
        try {
            leagues = catalogImporter.importCatalog(source);
        } catch (ImportValidationException e) {
            log.error(e.getMessage());
            return new ImportReport(e.getErrors().asList().stream().map(ValidationError::toString).toList(), List.of());
        }

        List<SeasonResult> results = new ArrayList<>();
        Map<String, Set<String>> dataset = new LinkedHashMap<>();
        for (League league : leagues) {
            List<String> labels = source.seasonLabels(league.getCode());
            dataset.put(league.getCode(), Set.copyOf(labels));
            if (!options.includesLeague(league.getCode())) {
                continue;
            }
            for (String label : labels) {
                if (!options.includesSeason(label)) {
                    continue;
                }
                SeasonResult result = seasonImporter.importSeason(league, label, source, options.force());
                logResult(result);
                results.add(result);
            }
        }
        ImportReport report = new ImportReport(List.of(), results);
        log.info("Import finished: {} imported, {} unchanged, {} failed",
                report.count(ImportReport.Status.IMPORTED), report.count(ImportReport.Status.SKIPPED),
                report.count(ImportReport.Status.FAILED));

        if (options.prune()) {
            if (!options.importsEverything()) {
                log.warn("Prune skipped: it only runs when every league and season is imported");
            } else if (report.hasFailures() || dataset.isEmpty()) {
                log.warn("Prune skipped: the import was not complete and clean");
            } else {
                pruner.prune(dataset);
            }
        }
        return report;
    }

    private static void logResult(SeasonResult result) {
        switch (result.status()) {
            case IMPORTED -> log.info("{}", result);
            case SKIPPED -> log.info("{} {}: skipped (unchanged)", result.league(), result.season());
            case FAILED -> log.error("{} {}: FAILED with {} problem(s):{}{}", result.league(), result.season(),
                    result.errors().size(), System.lineSeparator(),
                    String.join(System.lineSeparator(), result.errors().stream().limit(50).map(e -> "  " + e).toList()));
        }
    }
}
