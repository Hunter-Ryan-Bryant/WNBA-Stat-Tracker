package com.hunterbryant.wnbastats.common.csv;

/**
 * One problem found in an input file.
 *
 * @param file    file name relative to the import root, e.g. {@code wnba/seasons/2025/teams.csv}
 * @param line    1-based line number, or 0 for file-level problems
 * @param column  column name, or {@code null} when the problem is not tied to one column
 * @param message what is wrong
 */
public record ValidationError(String file, long line, String column, String message) {

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder(file);
        if (line > 0) {
            sb.append(':').append(line);
        }
        if (column != null) {
            sb.append(" [").append(column).append(']');
        }
        return sb.append(' ').append(message).toString();
    }
}
