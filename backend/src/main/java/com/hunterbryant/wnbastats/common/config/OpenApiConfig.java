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
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;
import org.springframework.aot.hint.TypeReference;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.ImportRuntimeHints;

/**
 * API metadata for the generated OpenAPI document. The server URL is relative so the committed
 * spec ({@code api/openapi.json}) is identical wherever it is generated.
 */
@Configuration
@ImportRuntimeHints(OpenApiConfig.NativeHints.class)
class OpenApiConfig {

    /**
     * Native image only. springdoc builds its OpenAPI 3.1 JSON with mappers that use its own Jackson
     * mixins: {@code SchemaTypeMixin} (whose {@code TypeSetDeserializer} reads a schema's
     * {@code "type": "string"} into swagger's type set) and the {@code Sorted*Mixin}s behind
     * {@code writer-with-order-by-keys}. Jackson finds them by reflection, which a native image only
     * allows for registered classes. Without these hints, array parameters' item schemas fail to copy
     * and come out with a non-standard {@code types} field, so the spec drifts from api/openapi.json.
     */
    static class NativeHints implements RuntimeHintsRegistrar {

        static final List<String> JACKSON_TYPES = List.of(
                "org.springdoc.core.mixins.SchemaTypeMixin",
                "org.springdoc.core.mixins.SortedOpenAPIMixin",
                "org.springdoc.core.mixins.SortedOpenAPIMixin31",
                "org.springdoc.core.mixins.SortedSchemaMixin",
                "org.springdoc.core.mixins.SortedSchemaMixin31",
                "org.springdoc.core.deserializers.TypeSetDeserializer");

        @Override
        public void registerHints(RuntimeHints hints, ClassLoader classLoader) {
            for (String type : JACKSON_TYPES) {
                hints.reflection().registerType(TypeReference.of(type),
                        MemberCategory.INVOKE_DECLARED_CONSTRUCTORS, MemberCategory.INVOKE_DECLARED_METHODS,
                        MemberCategory.ACCESS_DECLARED_FIELDS);
            }
        }
    }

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
