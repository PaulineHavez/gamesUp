package com.gamesup.common;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.MySQLContainer;

/**
 * Provides the MySQL container shared by all integration tests.
 * Every test class that imports it with the same configuration reuses the cached Spring context, so the same container.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    /** Starts MySQL with the same version as development and production: never "latest". */
    @Bean
    @ServiceConnection // Configures the datasource from the container: no URL in application-test.properties
    MySQLContainer<?> mysqlContainer() {
        return new MySQLContainer<>("mysql:8.4");
    }
}
