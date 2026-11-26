package com.hunterbryant.wnbastats.common.csv;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import java.util.LinkedHashSet;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.apache.commons.io.input.BOMInputStream;

/**
 * A parsed CSV file in the canonical import format: UTF-8 (BOM tolerated), comma-separated,
 * first row is a header, columns are matched by name so their order doesn't matter, blank lines
 * are skipped. Parse problems are recorded in {@link ValidationErrors}, never thrown.
 */
public final class CsvFile {

    private static final CSVFormat FORMAT = CSVFormat.DEFAULT.builder()
            .setHeader()
            .setSkipHeaderRecord(true)
            .setIgnoreEmptyLines(true)
            .setTrim(true)
            .get();

    private final String name;
    private final Set<String> columns;
    private final List<CsvRow> rows;

    private CsvFile(String name, Set<String> columns, List<CsvRow> rows) {
        this.name = name;
        this.columns = columns;
        this.rows = rows;
    }

    /**
     * Reads a file, checking that every required column is present. A file with missing columns
     * yields no rows (its values can't be interpreted) and one error per missing column.
     */
    public static CsvFile read(InputStream input, String name, Collection<String> requiredColumns,
                               ValidationErrors errors) throws IOException {
        try (Reader reader = new InputStreamReader(
                BOMInputStream.builder().setInputStream(input).get(), StandardCharsets.UTF_8);
             CSVParser parser = CSVParser.parse(reader, FORMAT)) {

            Set<String> columns = new LinkedHashSet<>(parser.getHeaderNames());
            List<String> missing = requiredColumns.stream().filter(c -> !columns.contains(c)).toList();
            if (!missing.isEmpty()) {
                missing.forEach(column -> errors.add(name, 1, column, "required column is missing"));
                return new CsvFile(name, columns, List.of());
            }

            List<CsvRow> rows = new ArrayList<>();
            for (CSVRecord record : parser) {
                long line = parser.getCurrentLineNumber();
                if (!record.isConsistent()) {
                    errors.add(name, line, null, "has " + record.size() + " values but the header has "
                            + columns.size() + " columns");
                    continue;
                }
                Map<String, String> values = new LinkedHashMap<>(record.toMap());
                rows.add(new CsvRow(name, line, values, errors));
            }
            return new CsvFile(name, columns, rows);
        } catch (IllegalArgumentException | IllegalStateException e) {
            // commons-csv signals malformed headers (duplicates, blanks) and quoting errors this way.
            errors.addFileError(name, "is not valid CSV: " + e.getMessage());
            return new CsvFile(name, Set.of(), List.of());
        }
    }

    public String name() {
        return name;
    }

    public Set<String> columns() {
        return columns;
    }

    public List<CsvRow> rows() {
        return rows;
    }
}
