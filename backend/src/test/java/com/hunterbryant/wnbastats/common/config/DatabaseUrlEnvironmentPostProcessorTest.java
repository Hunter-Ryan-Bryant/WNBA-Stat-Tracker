package com.hunterbryant.wnbastats.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

class DatabaseUrlEnvironmentPostProcessorTest {

    private final DatabaseUrlEnvironmentPostProcessor processor = new DatabaseUrlEnvironmentPostProcessor();

    @Test
    void translatesAHostStyleUrlIntoJdbcProperties() {
        assertThat(DatabaseUrlEnvironmentPostProcessor.toDatasourceProperties(
                "postgres://wnba_user:p%40ss%3Aword@dpg-abc123-a.oregon-postgres.render.com:5432/wnba"))
                .containsEntry("spring.datasource.url", "jdbc:postgresql://dpg-abc123-a.oregon-postgres.render.com:5432/wnba")
                .containsEntry("spring.datasource.username", "wnba_user")
                .containsEntry("spring.datasource.password", "p@ss:word");
    }

    @Test
    void keepsQueryOptionsAndAllowsAMissingPort() {
        assertThat(DatabaseUrlEnvironmentPostProcessor.toDatasourceProperties(
                "postgresql://neon:secret@ep-cool-name.us-east-2.aws.neon.tech/wnba?sslmode=require"))
                .containsEntry("spring.datasource.url",
                        "jdbc:postgresql://ep-cool-name.us-east-2.aws.neon.tech/wnba?sslmode=require");
    }

    @Test
    void renamesLibpqParametersTheJdbcDriverSpellsDifferently() {
        // A Neon connection string, as copied from its console.
        assertThat(DatabaseUrlEnvironmentPostProcessor.toDatasourceProperties(
                "postgresql://neondb_owner:npg_secret@ep-cool-name-a1b2c3d4.us-east-2.aws.neon.tech/neondb"
                        + "?sslmode=require&channel_binding=require"))
                .containsEntry("spring.datasource.url", "jdbc:postgresql://ep-cool-name-a1b2c3d4.us-east-2.aws.neon.tech"
                        + "/neondb?sslmode=require&channelBinding=require")
                .containsEntry("spring.datasource.username", "neondb_owner")
                .containsEntry("spring.datasource.password", "npg_secret");
    }

    @Test
    void rejectsOtherSchemesAndIncompleteUrlsWithoutLeakingSecrets() {
        assertThatThrownBy(() -> DatabaseUrlEnvironmentPostProcessor.toDatasourceProperties("mysql://u:hunter2@h/db"))
                .hasMessageContaining("postgres://").hasMessageNotContaining("hunter2");
        assertThatThrownBy(() -> DatabaseUrlEnvironmentPostProcessor.toDatasourceProperties("postgres://u:hunter2@host"))
                .hasMessageContaining("database name").hasMessageNotContaining("hunter2");
        assertThatThrownBy(() -> DatabaseUrlEnvironmentPostProcessor.toDatasourceProperties("postgres://u:hunter2@ho st/db"))
                .hasMessageNotContaining("hunter2");
    }

    @Test
    void explicitDatasourceSettingsWin() {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("test", Map.of(
                "DATABASE_URL", "postgres://u:p@host:5432/db",
                "spring.datasource.url", "jdbc:postgresql://explicit/db")));

        processor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://explicit/db");
        assertThat(environment.getPropertySources().contains(DatabaseUrlEnvironmentPostProcessor.SOURCE_NAME)).isFalse();
    }

    @Test
    void appliesWhenOnlyDatabaseUrlIsSet() {
        StandardEnvironment environment = new StandardEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("test",
                Map.of("DATABASE_URL", "postgres://u:p@host:5432/db")));

        processor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://host:5432/db");
        assertThat(environment.getProperty("spring.datasource.username")).isEqualTo("u");
    }
}
