package com.hunterbryant.wnbastats.common.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import java.util.List;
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
}
