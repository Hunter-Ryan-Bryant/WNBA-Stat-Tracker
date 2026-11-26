package com.hunterbryant.wnbastats;

import org.springframework.boot.SpringApplication;

/**
 * Runs the app against a throwaway Testcontainers Postgres instead of compose.yaml:
 * {@code ./mvnw spring-boot:test-run}.
 */
public class TestWnbaStatsApplication {

    public static void main(String[] args) {
        SpringApplication.from(WnbaStatsApplication::main)
                .with(TestcontainersConfiguration.class)
                .run(args);
    }
}
