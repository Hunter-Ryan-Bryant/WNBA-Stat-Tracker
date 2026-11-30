package com.hunterbryant.wnbastats.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.aot.hint.MemberCategory;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.predicate.RuntimeHintsPredicates;

/** The production image is a native executable; these hints keep its OpenAPI spec exact. */
class NativeHintsTest {

    @Test
    void registersSpringdocsJacksonMixinsForReflection() throws ClassNotFoundException {
        RuntimeHints hints = new RuntimeHints();
        new OpenApiConfig.NativeHints().registerHints(hints, getClass().getClassLoader());

        for (String name : OpenApiConfig.NativeHints.JACKSON_TYPES) {
            // The class must exist: one renamed in a springdoc upgrade would otherwise be skipped
            // silently, and only the native image would notice.
            Class<?> type = Class.forName(name);
            assertThat(RuntimeHintsPredicates.reflection().onType(type)
                    .withMemberCategory(MemberCategory.INVOKE_DECLARED_METHODS)).accepts(hints);
        }
    }
}
