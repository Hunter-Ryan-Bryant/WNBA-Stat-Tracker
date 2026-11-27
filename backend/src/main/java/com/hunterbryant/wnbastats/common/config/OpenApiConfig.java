package com.hunterbryant.wnbastats.common.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.servers.Server;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * API metadata for the generated OpenAPI document. The server URL is relative so the committed
 * spec ({@code api/openapi.json}) is identical wherever it is generated.
 */
@Configuration
class OpenApiConfig {

    @Bean
    OpenAPI wnbaStatsOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("WNBA Stats API")
                        .version("v1")
                        .description("""
                                Read-only statistics API for a multi-league sports stats platform, \
                                launching with the WNBA. League-scoped resources live under \
                                /api/v1/leagues/{league}; players are global. Stat values are maps keyed \
                                by stat field (see /api/v1/leagues/{league}/stats/fields), so the same \
                                API serves every sport. Errors are RFC 9457 problem details.""")
                        .license(new License().name("MIT").url("https://opensource.org/licenses/MIT")))
                .servers(List.of(new Server().url("/").description("This server")));
    }

    /**
     * Makes the response schemas say exactly what the JSON looks like, so generated clients get
     * precise types:
     * <ul>
     *   <li>Every property is <em>required</em>: Jackson writes every record component, including
     *       nulls, so a key is never missing. Whether its value can be null is stated separately,
     *       by {@code @Nullable} on the record component.</li>
     *   <li>Stat maps ({@code Map<String, Number>}) may hold null values, e.g. 3P% with no attempts.</li>
     * </ul>
     */
    @Bean
    OpenApiCustomizer exactResponseSchemas() {
        return openApi -> {
            if (openApi.getComponents() == null || openApi.getComponents().getSchemas() == null) {
                return;
            }
            for (Schema<?> schema : openApi.getComponents().getSchemas().values()) {
                Map<String, Schema> properties = schema.getProperties();
                if (properties == null || properties.isEmpty()) {
                    continue;
                }
                schema.setRequired(new ArrayList<>(new TreeSet<>(properties.keySet())));
                for (Schema<?> property : properties.values()) {
                    if (property.getAdditionalProperties() instanceof Schema<?> values
                            && values.getTypes() != null && values.getTypes().contains("number")) {
                        values.addType("null");
                    }
                }
            }
        };
    }
}
