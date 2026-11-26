package com.hunterbryant.wnbastats;

import org.springframework.boot.SpringApplication;

/**
 * Runs the app (dev profile, sample-data import) against a throwaway Testcontainers Postgres
 * instead of compose.yaml: {@code ./mvnw spring-boot:test-run}.
 */
public class TestWnbaStatsApplication {

    public static void main(String[] args) {
        System.setProperty("spring.docker.compose.enabled", "false");
        SpringApplication.from(WnbaStatsApplication::main)
                .with(TestcontainersConfiguration.class)
                .run(args);
    }
}
