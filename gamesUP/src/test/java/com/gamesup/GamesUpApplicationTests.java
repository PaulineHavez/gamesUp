package com.gamesup;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/** Checks that the whole application starts: Spring context, Flyway migrations on MySQL and JWT keys. */
@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class GamesUpApplicationTests {

    @Test
    void contextLoads() {
    }
}
