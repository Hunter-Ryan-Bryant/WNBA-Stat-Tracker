package com.hunterbryant.wnbastats.importer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourcePatternResolver;

/**
 * Resolves files under an import root, which may be on the classpath (inside the jar) or on
 * disk. Layout:
 *
 * <pre>
 * leagues.csv
 * {league}/conferences.csv                 (optional)
 * {league}/seasons/{label}/season.csv
 * {league}/seasons/{label}/teams.csv
 * {league}/seasons/{label}/players.csv
 * {league}/seasons/{label}/player_stats.csv
 * </pre>
 */
final class ImportSource {

    private final String location;
    private final ResourcePatternResolver resolver;

    ImportSource(String location, ResourcePatternResolver resolver) {
        this.location = location.endsWith("/") ? location : location + "/";
        this.resolver = resolver;
    }

    String location() {
        return location;
    }

    /** A file relative to the import root, if it exists. */
    Optional<Resource> find(String relativePath) {
        Resource resource = resolver.getResource(location + relativePath);
        return resource.exists() ? Optional.of(resource) : Optional.empty();
    }

    byte[] read(Resource resource) {
        try (var in = resource.getInputStream()) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + resource.getDescription(), e);
        }
    }

    /** Season labels with a {@code season.csv} under {@code {league}/seasons/}, sorted. */
    List<String> seasonLabels(String leagueCode) {
        try {
            Resource[] found = resolver.getResources(location + leagueCode + "/seasons/*/season.csv");
            return Arrays.stream(found)
                    .map(ImportSource::parentDirectoryName)
                    .filter(Objects::nonNull)
                    .distinct()
                    .sorted()
                    .toList();
        } catch (IOException e) {
            // A league with no seasons directory has no seasons; anything else is a real error.
            if (find(leagueCode + "/seasons/").isEmpty()) {
                return List.of();
            }
            throw new UncheckedIOException("Could not list seasons for " + leagueCode, e);
        }
    }

    private static String parentDirectoryName(Resource seasonFile) {
        try {
            String path = seasonFile.getURI().toString();
            String[] parts = path.split("/");
            return parts.length >= 2 ? parts[parts.length - 2] : null;
        } catch (IOException e) {
            return null;
        }
    }
}
