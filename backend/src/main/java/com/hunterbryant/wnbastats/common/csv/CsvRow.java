package com.hunterbryant.wnbastats.common.csv;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.Objects;

/**
 * One data row of a CSV file, with typed accessors that record problems instead of throwing.
 * Callers read every field they need, then check {@link ValidationErrors} once, so a single
 * run reports every bad value in the file. Blank cells are treated as missing ({@code null}).
 */
public final class CsvRow {

    private final String file;
    private final long line;
    private final Map<String, String> values;
    private final ValidationErrors errors;

    CsvRow(String file, long line, Map<String, String> values, ValidationErrors errors) {
        this.file = file;
        this.line = line;
        this.values = values;
        this.errors = errors;
    }

    public String file() {
        return file;
    }

    public long line() {
        return line;
    }

    /** Records a problem with this row (e.g. a cross-field check that failed). */
    public void error(String column, String message) {
        errors.add(file, line, column, message);
    }

    public boolean hasColumn(String column) {
        return values.containsKey(column);
    }

    /** The trimmed value, or {@code null} if the column is absent or blank. */
    public String optionalString(String column) {
        String raw = values.get(column);
        return raw == null || raw.isBlank() ? null : raw.strip();
    }

    public String requiredString(String column) {
        String value = optionalString(column);
        if (value == null) {
            error(column, "is required");
        }
        return value;
    }

    public Integer optionalInt(String column) {
        String value = optionalString(column);
        if (value == null) {
            return null;
        }
        try {
            return Integer.valueOf(value);
        } catch (NumberFormatException e) {
            error(column, "must be a whole number, got '" + value + "'");
            return null;
        }
    }

    /** A required integer; returns 0 after recording an error so callers can keep validating. */
    public int requiredInt(String column) {
        if (optionalString(column) == null) {
            error(column, "is required");
            return 0;
        }
        Integer value = optionalInt(column);
        return value == null ? 0 : value;
    }

    /** A required integer that must be zero or more. */
    public int requiredNonNegativeInt(String column) {
        int value = requiredInt(column);
        if (value < 0) {
            error(column, "must be >= 0, got " + value);
        }
        return value;
    }

    public BigDecimal requiredDecimal(String column) {
        String value = requiredString(column);
        if (value == null) {
            return BigDecimal.ZERO;
        }
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException e) {
            error(column, "must be a number, got '" + value + "'");
            return BigDecimal.ZERO;
        }
    }

    /** An ISO-8601 date ({@code yyyy-MM-dd}). */
    public LocalDate optionalDate(String column) {
        String value = optionalString(column);
        if (value == null) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            error(column, "must be a date like 1996-08-08, got '" + value + "'");
            return null;
        }
    }

    public boolean optionalBoolean(String column, boolean defaultValue) {
        String value = optionalString(column);
        if (value == null) {
            return defaultValue;
        }
        return switch (value.toLowerCase()) {
            case "true", "yes", "1" -> true;
            case "false", "no", "0" -> false;
            default -> {
                error(column, "must be true or false, got '" + value + "'");
                yield defaultValue;
            }
        };
    }

    @Override
    public String toString() {
        return file + ":" + line;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof CsvRow other && line == other.line && Objects.equals(file, other.file);
    }

    @Override
    public int hashCode() {
        return Objects.hash(file, line);
    }
}
