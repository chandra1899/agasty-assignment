package com.rag.config;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@TestConfiguration
@Testcontainers
public class TestDatabaseConfig {

    @Container
    public static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("pgvector/pgvector:pg16")
            .withDatabaseName("rag_test_db")
            .withUsername("postgres")
            .withPassword("postgres")
            .withExposedPorts(5432);

    @Bean
    public static PostgreSQLContainer<?> postgresContainer() {
        return postgres;
    }
}
