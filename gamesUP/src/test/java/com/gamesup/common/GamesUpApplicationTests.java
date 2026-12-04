package com.gamesup.common;

import org.junit.jupiter.api.Test;

/**
 * Checks that the whole application starts: Spring context, Flyway migrations on MySQL and JWT keys.
 * Same configuration as the other integration tests: it reuses their cached Spring context and container.
 */
@IntegrationTest
class GamesUpApplicationTests {

    @Test
    void contextLoads() {
    }
}
