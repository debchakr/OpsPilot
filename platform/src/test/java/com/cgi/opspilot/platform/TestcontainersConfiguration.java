package com.cgi.opspilot.platform;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * PostgreSQL for the tests. {@link ServiceConnection} points spring.datasource.* at the container.
 *
 * <p>The image is pgvector, the same as docker-compose, because migration V1 runs {@code CREATE EXTENSION vector}.
 * The container is one static instance shared by every cached Spring context in the test JVM, so test classes
 * with different configuration (e.g. SampleDataSeederIT) do not each start their own database. The bean has
 * {@code destroyMethod = ""} so closing one context never stops it for the others; Testcontainers' Ryuk
 * removes it when the JVM exits.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg16").asCompatibleSubstituteFor("postgres"));

    @Bean(destroyMethod = "")
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return POSTGRES;   // started by Spring Boot's Testcontainers support if not running yet
    }
}
