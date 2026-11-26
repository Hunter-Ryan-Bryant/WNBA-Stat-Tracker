package com.hunterbryant.wnbastats.importer;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Runs the data import on startup when {@code app.import.enabled=true}. With
 * {@code app.import.exit-after=true} it acts as a CLI and exits when done:
 *
 * <pre>java -jar app.jar --app.import.enabled=true --app.import.exit-after=true --app.import.force=true</pre>
 */
@Component
@Order(0)
@ConditionalOnProperty(prefix = "app.import", name = "enabled", havingValue = "true")
class ImportRunner implements ApplicationRunner {

    private final DataImporter importer;
    private final ImportProperties properties;
    private final ConfigurableApplicationContext context;

    ImportRunner(DataImporter importer, ImportProperties properties, ConfigurableApplicationContext context) {
        this.importer = importer;
        this.properties = properties;
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) {
        ImportReport report = importer.importAll(properties.toOptions());
        if (properties.exitAfter()) {
            int exitCode = report.hasFailures() ? 1 : 0;
            System.exit(SpringApplication.exit(context, () -> exitCode));
        }
        if (report.hasFailures() && properties.failOnError()) {
            throw new IllegalStateException("Data import failed; see the errors above. "
                    + "Fix the files, or set app.import.fail-on-error=false to start anyway.");
        }
    }
}
