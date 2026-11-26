package com.hunterbryant.wnbastats.sport;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Describes one stat a sport module exposes. The API publishes these so clients can render
 * tables, leaderboards and charts for any sport without sport-specific code.
 *
 * @param key            stable API key, e.g. {@code ppg}; used in sort params and stat maps
 * @param label          human-readable name, e.g. "Points per game"
 * @param abbreviation   column header, e.g. "PPG"
 * @param kind           value interpretation and formatting hint
 * @param group          display grouping, e.g. "scoring" or "shooting"
 * @param sortable       whether leaderboards may sort by this field
 * @param higherIsBetter false for stats like turnovers, where lower values rank better
 */
public record StatFieldDescriptor(
        String key,
        String label,
        String abbreviation,
        StatKind kind,
        String group,
        boolean sortable,
        boolean higherIsBetter) {

    private static final Pattern KEY_FORMAT = Pattern.compile("^[a-z][a-z0-9_]*$");

    public StatFieldDescriptor {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(abbreviation, "abbreviation");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(group, "group");
        if (!KEY_FORMAT.matcher(key).matches()) {
            throw new IllegalArgumentException("Stat key must be lower_snake_case: " + key);
        }
    }
}
