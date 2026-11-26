package com.hunterbryant.wnbastats.common.csv;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class CsvFileTest {

    private final ValidationErrors errors = new ValidationErrors();

    private CsvFile read(String content, String... required) throws IOException {
        return read(content.getBytes(StandardCharsets.UTF_8), required);
    }

    private CsvFile read(byte[] content, String... required) throws IOException {
        return CsvFile.read(new ByteArrayInputStream(content), "test.csv", List.of(required), errors);
    }

    @Test
    void matchesColumnsByNameAndTreatsBlankCellsAsMissing() throws IOException {
        CsvFile csv = read("name,team,g\n  Jane Doe , LVA ,\n", "team", "name");

        CsvRow row = csv.rows().getFirst();
        assertThat(row.requiredString("name")).isEqualTo("Jane Doe");
        assertThat(row.requiredString("team")).isEqualTo("LVA");
        assertThat(row.optionalInt("g")).isNull();
        assertThat(errors.isEmpty()).isTrue();
    }

    @Test
    void reportsTypedValueProblemsWithFileLineAndColumn() throws IOException {
        CsvFile csv = read("a,b,d\n1,2,2024-01-01\n\nx,-3,01/02/2024\n", "a", "b");

        CsvRow good = csv.rows().get(0);
        assertThat(good.requiredInt("a")).isEqualTo(1);
        assertThat(good.optionalDate("d")).hasToString("2024-01-01");

        CsvRow bad = csv.rows().get(1); // line 4: the blank line 3 is skipped but still counted
        bad.requiredInt("a");
        bad.requiredNonNegativeInt("b");
        bad.optionalDate("d");
        assertThat(errors.asList()).extracting(ValidationError::toString).containsExactly(
                "test.csv:4 [a] must be a whole number, got 'x'",
                "test.csv:4 [b] must be >= 0, got -3",
                "test.csv:4 [d] must be a date like 1996-08-08, got '01/02/2024'");
    }

    @Test
    void lineNumbersAreRightWithoutATrailingNewlineAndWithWindowsLineEndings() throws IOException {
        assertThat(read("a\n1\n2", "a").rows()).extracting(CsvRow::line).containsExactly(2L, 3L);
        assertThat(read("a\r\n1\r\n\r\n2\r\n", "a").rows()).extracting(CsvRow::line).containsExactly(2L, 4L);
    }

    @Test
    void missingRequiredColumnsYieldNoRows() throws IOException {
        CsvFile csv = read("a,c\n1,2\n", "a", "b");

        assertThat(csv.rows()).isEmpty();
        assertThat(errors.asList()).extracting(ValidationError::toString)
                .containsExactly("test.csv:1 [b] required column is missing");
    }

    @Test
    void toleratesAUtf8ByteOrderMark() throws IOException {
        byte[] bom = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
        byte[] body = "code,name\nwnba,WNBA\n".getBytes(StandardCharsets.UTF_8);
        byte[] content = new byte[bom.length + body.length];
        System.arraycopy(bom, 0, content, 0, bom.length);
        System.arraycopy(body, 0, content, bom.length, body.length);

        CsvFile csv = read(content, "code");

        assertThat(csv.rows().getFirst().requiredString("code")).isEqualTo("wnba");
        assertThat(errors.isEmpty()).isTrue();
    }

    @Test
    void handlesQuotedValuesAndFlagsRowsWithTheWrongNumberOfValues() throws IOException {
        CsvFile csv = read("name,college\n\"Wilson, A'ja\",South Carolina\nonly-one-value\n", "name");

        assertThat(csv.rows()).singleElement()
                .satisfies(row -> assertThat(row.requiredString("name")).isEqualTo("Wilson, A'ja"));
        assertThat(errors.asList()).extracting(ValidationError::toString)
                .containsExactly("test.csv:3 has 1 values but the header has 2 columns");
    }

    @Test
    void parsesBooleansLeniently() throws IOException {
        CsvFile csv = read("flag\ntrue\nNo\nmaybe\n");

        assertThat(csv.rows()).extracting(r -> r.optionalBoolean("flag", false)).containsExactly(true, false, false);
        assertThat(errors.asList()).singleElement().hasToString("test.csv:4 [flag] must be true or false, got 'maybe'");
    }
}
