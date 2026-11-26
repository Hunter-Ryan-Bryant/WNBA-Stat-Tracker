package com.hunterbryant.wnbastats;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Keeps the committed API contract ({@code api/openapi.json}) in sync with the code. The
 * frontend generates its typed client from that file, so an API change shows up as a reviewable
 * diff here. Regenerate after an intentional change:
 *
 * <pre>./mvnw test -Dtest=OpenApiSnapshotTest -Dopenapi.update=true</pre>
 */
class OpenApiSnapshotTest extends SampleDataTest {

    static final Path SNAPSHOT = Path.of("..", "api", "openapi.json");

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    MockMvcTester mvc;

    @Test
    void committedSpecMatchesTheCode() throws IOException {
        MvcTestResult result = mvc.get().uri("/v3/api-docs").exchange();
        assertThat(result).hasStatusOk();
        JsonNode actual = JSON.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
        // The pretty printer uses the OS line separator; normalize so the file is identical everywhere.
        String pretty = JSON.writerWithDefaultPrettyPrinter().writeValueAsString(actual).replace("\r\n", "\n") + "\n";

        if (Boolean.getBoolean("openapi.update")) {
            Files.createDirectories(SNAPSHOT.getParent());
            Files.writeString(SNAPSHOT, pretty, StandardCharsets.UTF_8);
            return;
        }
        if (!Files.exists(SNAPSHOT)) {
            fail("Missing " + SNAPSHOT.toAbsolutePath().normalize()
                    + ". Generate it with: ./mvnw test -Dtest=OpenApiSnapshotTest -Dopenapi.update=true");
        }
        JsonNode committed = JSON.readTree(Files.readString(SNAPSHOT, StandardCharsets.UTF_8));
        assertThat(actual)
                .as("API contract changed. If intended, regenerate api/openapi.json with "
                        + "-Dopenapi.update=true and commit it with the change.")
                .isEqualTo(committed);
    }
}
