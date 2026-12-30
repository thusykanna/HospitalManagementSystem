package com.qless.backend;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.testcontainers.postgresql.PostgreSQLContainer;

class QueueAllocationMigrationTests {
    @Test
    void upgradingExistingQueuesPreservesHistoryAndContinuesNumbering() {
        try (var postgres = new PostgreSQLContainer("postgres:16")) {
            postgres.start();
            var db = new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
            Flyway.configure().dataSource(db).target("7").load().migrate();
            new ResourceDatabasePopulator(new ClassPathResource("db/demo/catalog.sql"),
                    new ClassPathResource("db/demo/session.sql"),
                    new ClassPathResource("queue/reception.sql")).execute(db);
            var jdbc = new JdbcTemplate(db);
            jdbc.update("INSERT INTO doctor_queue_state (session_id) SELECT id FROM doctor_sessions");
            // Reverse UUID order deliberately. The initial audit events tell us who arrived first.
            jdbc.update("""
                    INSERT INTO queue_tokens (id, session_id, source, lane, changed_by, changed_at)
                    SELECT uuid, '00000000-0000-4000-8000-000000000021'::uuid, 'WALK_IN', 'WALK_IN',
                           '10000000-0000-4000-8000-000000000007'::uuid, now()
                    FROM (VALUES ('20000000-0000-4000-8000-000000000002'::uuid),
                                 ('20000000-0000-4000-8000-000000000001'::uuid)) AS tokens(uuid)
                    ORDER BY tokens.uuid DESC
                    """);
            jdbc.update("UPDATE queue_tokens SET status='CALLED' WHERE id='20000000-0000-4000-8000-000000000002'");

            Flyway.configure().dataSource(db).target("8").load().migrate();

            assertEquals(List.of("1:CALLED", "2:WAITING"), jdbc.queryForList("""
                    SELECT token_number || ':' || status FROM queue_tokens ORDER BY token_number
                    """, String.class));
            assertEquals(3, jdbc.queryForObject("SELECT count(*) FROM token_events", Integer.class));
            assertEquals(0, jdbc.queryForObject("SELECT count(arrival_id) FROM queue_tokens", Integer.class));
            assertEquals(List.of(2L, 0L), jdbc.queryForList(
                    "SELECT last_token_number FROM doctor_queue_state ORDER BY session_id", Long.class));
            assertEquals(3L, jdbc.queryForObject("""
                    INSERT INTO queue_tokens (id, session_id, source, lane, changed_by, changed_at, arrival_id)
                    SELECT gen_random_uuid(), session_id, source, lane, changed_by, now(), gen_random_uuid()
                    FROM queue_tokens WHERE token_number = 1 RETURNING token_number
                    """, Long.class));
        }
    }
}
