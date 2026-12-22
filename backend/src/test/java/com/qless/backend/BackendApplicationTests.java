package com.qless.backend;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@Import(BackendApplicationTests.DatabaseConfig.class)
class BackendApplicationTests {

    @TestConfiguration(proxyBeanMethods = false)
    static class DatabaseConfig {

        @Bean
        @ServiceConnection
        PostgreSQLContainer postgres() {
            return new PostgreSQLContainer("postgres:16")
                    .withDatabaseName("qless_test");
        }
    }

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Test
    void applicationStartsAndBaselineMigrationSucceeds() {
        String database = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        assertEquals("qless_test", database);

        Integer successfulMigrations = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM flyway_schema_history
                WHERE version = '1' AND success = true
                """,
                Integer.class
        );

        assertEquals(Integer.valueOf(1), successfulMigrations);
    }
}