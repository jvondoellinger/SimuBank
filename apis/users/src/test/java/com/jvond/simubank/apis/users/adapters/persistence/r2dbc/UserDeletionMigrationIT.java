package com.jvond.simubank.apis.users.adapters.persistence.r2dbc;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.sql.DriverManager;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class UserDeletionMigrationIT {
    @Test
    void upgradesPreviousSchedulesWithoutDeletingUsers() throws Exception {
        try (var postgres = new PostgreSQLContainer("postgres:17")) {
            postgres.start();
            var configuration = Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
                .locations("classpath:db/migration/postgresql/users")
                .schemas("simubank")
                .defaultSchema("simubank");
            configuration.target("1").load().migrate();
            UUID id = UUID.randomUUID();
            Instant requested = Instant.parse("2026-03-01T12:00:00Z");
            try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(),
                postgres.getPassword())) {
                try (var insert = connection.prepareStatement("""
                        INSERT INTO simubank.users (id, email, display_name, status, created_at, updated_at,
                            deletion_requested_at, deletion_scheduled_at, status_before_deletion, version)
                        VALUES (?, 'legacy@example.invalid', 'Legacy', 'DELETION_SCHEDULED', ?, ?, ?, ?, 'PENDING', 4)
                        """)) {
                    insert.setObject(1, id);
                    insert.setObject(2, OffsetDateTime.parse(requested.minusSeconds(1).toString()));
                    insert.setObject(3, OffsetDateTime.parse(requested.toString()));
                    insert.setObject(4, OffsetDateTime.parse(requested.toString()));
                    insert.setObject(5, OffsetDateTime.parse(requested.plus(Duration.ofDays(90)).toString()));
                    assertEquals(1, insert.executeUpdate());
                }
                configuration.target("2").load().migrate();
                try (var query = connection.prepareStatement(
                    "SELECT status, deletion_requested_at, deletion_scheduled_at, version FROM simubank.users WHERE id = ?")) {
                    query.setObject(1, id);
                    try (var row = query.executeQuery()) {
                        assertTrue(row.next());
                        assertEquals("DELETION_SCHEDULED", row.getString("status"));
                        assertEquals(requested,
                            row.getObject("deletion_requested_at", OffsetDateTime.class).toInstant());
                        assertEquals(requested.plus(Duration.ofDays(30)),
                            row.getObject("deletion_scheduled_at", OffsetDateTime.class).toInstant());
                        assertEquals(5L, row.getLong("version"));
                    }
                }
            }
        }
    }
}
