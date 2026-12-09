package com.bluemoon.residency;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.core.io.FileSystemResource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@EnabledIfEnvironmentVariable(named = "BE1_UPGRADE_TEST_DB", matches = "bluemoonbe1test[0-9a-f]{12}upgrade")
class ResidencyUpgradeTests {

    private static final Path MIGRATIONS = Path.of("..", "database", "migrations");

    @Test
    void upgradesTheRepoLegacySchemaAndPreservesConfirmedAndAmbiguousHistory() throws Exception {
        try (var connection = DriverManager.getConnection(
                System.getenv("BE1_UPGRADE_TEST_URL"),
                System.getenv("SPRING_DATASOURCE_USERNAME"),
                System.getenv("SPRING_DATASOURCE_PASSWORD"))) {
            var jdbc = JdbcClient.create(new SingleConnectionDataSource(connection, true));
            assertThat(jdbc.sql("SELECT DATABASE()").query(String.class).single())
                    .isEqualTo(System.getenv("BE1_UPGRADE_TEST_DB"));
            assertThat(schemaState(connection)).isEqualTo("BEFORE_001");
            addLegacyFixtures(jdbc);
            var originalResidents = residentSnapshot(jdbc);
            var originalLogs = logSnapshot(jdbc);
            long payments = jdbc.sql("SELECT COUNT(*) FROM payments").query(Long.class).single();

            apply(connection, "001_residency_absences.sql");
            assertThat(schemaState(connection)).isEqualTo("AFTER_001");
            assertThat(logSnapshot(jdbc)).isEqualTo(originalLogs);
            jdbc.sql("""
                    INSERT INTO residency_logs (id, resident_id, change_type, start_date)
                    VALUES (952, 2, 'QUAY_VE', '2024-02-05')
                    """).update();
            jdbc.sql("""
                    INSERT INTO residency_absences (departure_log_id, expected_return_date, return_log_id)
                    VALUES (951, '2024-02-04', 952)
                    """).update();
            var logsAfter001 = logSnapshot(jdbc);

            apply(connection, "002_residency_memberships.sql");
            assertThat(schemaState(connection)).isEqualTo("SCHEMA_COMPLETE");
            apply(connection, "003_residency_membership_backfill.sql");
            assertThat(residentSnapshot(jdbc)).isEqualTo(originalResidents);
            assertThat(logSnapshot(jdbc)).isEqualTo(logsAfter001);
            assertThat(jdbc.sql("SELECT COUNT(*) FROM payments").query(Long.class).single()).isEqualTo(payments);

            var memberships = membershipSnapshot(jdbc);
            assertThat(memberships).hasSize(13).contains(
                    "2:2:2023-06-15:OPEN", "7:3:2023-08-01:OPEN",
                    "10:4:2024-01-10:2026-08-15", "905:1:2025-01-01:OPEN");
            assertThat(jdbc.sql("""
                    SELECT r.id
                    FROM residents r
                    WHERE NOT EXISTS (SELECT 1 FROM residency_memberships m WHERE m.resident_id = r.id)
                    ORDER BY r.id
                    """).query(Long.class).list()).containsExactly(901L, 902L, 903L, 904L, 906L);
            assertThat(jdbc.sql("""
                    SELECT CONCAT_WS(':', departure_log_id, expected_return_date, return_log_id)
                    FROM residency_absences
                    """).query(String.class).list()).containsExactly("951:2024-02-04:952");
            assertThat(jdbc.sql("""
                    SELECT CONCAT_WS(':', resident_id, start_date, end_date)
                    FROM residency_logs l
                    WHERE change_type = 'TAM_VANG'
                      AND NOT EXISTS (SELECT 1 FROM residency_absences a WHERE a.departure_log_id = l.id)
                    """).query(String.class).list()).containsExactly("7:2026-09-05:2027-06-30");
            assertThatThrownBy(() -> jdbc.sql("""
                    INSERT INTO residency_memberships (resident_id, apartment_id, start_date)
                    VALUES (2, 2, '2026-12-01')
                    """).update()).isInstanceOf(DuplicateKeyException.class);

            assertThat(schemaState(connection)).isEqualTo("SCHEMA_COMPLETE");
            apply(connection, "003_residency_membership_backfill.sql");
            assertThat(membershipSnapshot(jdbc)).isEqualTo(memberships);
            assertThat(jdbc.sql("""
                    SELECT resident_id FROM residency_memberships
                    WHERE end_date IS NULL GROUP BY resident_id HAVING COUNT(*) > 1
                    """).query(Long.class).list()).isEmpty();
        }
    }

    private void addLegacyFixtures(JdbcClient jdbc) {
        jdbc.sql("""
                INSERT INTO residents (id, apartment_id, full_name, residency_status, move_in_date, move_out_date,
                                       date_of_birth) VALUES
                (901, 1, 'Unknown start', 'THUONG_TRU', NULL, NULL, NULL),
                (902, 1, 'Conflicting end', 'DA_CHUYEN_DI', '2025-02-01', '2025-01-01', NULL),
                (903, 1, 'Unknown status', NULL, '2025-01-01', NULL, NULL),
                (904, 1, 'Conflicting history', 'THUONG_TRU', '2025-01-01', NULL, NULL),
                (905, 1, 'Confirmed start', 'THUONG_TRU', '2025-01-01', NULL, NULL),
                (906, 1, 'Conflicting birth date', 'THUONG_TRU', '2025-01-01', NULL, '2025-02-01')
                """).update();
        jdbc.sql("""
                INSERT INTO residency_logs (id, resident_id, change_type, start_date, reason) VALUES
                (950, 904, 'CHUYEN_DI', '2025-05-01', 'Conflicts with active profile'),
                (951, 2, 'TAM_VANG', '2024-02-01', 'Sample absence with a later verified return')
                """).update();
    }

    private List<String> residentSnapshot(JdbcClient jdbc) {
        return jdbc.sql("""
                SELECT CONCAT_WS(':', id, apartment_id, COALESCE(residency_status, '?'),
                                 COALESCE(move_in_date, '?'), COALESCE(move_out_date, '?'))
                FROM residents ORDER BY id
                """).query(String.class).list();
    }

    private List<String> logSnapshot(JdbcClient jdbc) {
        return jdbc.sql("""
                SELECT CONCAT_WS(':', id, resident_id, change_type, start_date, COALESCE(end_date, '?'),
                                 COALESCE(reason, ''), created_at)
                FROM residency_logs ORDER BY id
                """).query(String.class).list();
    }

    private List<String> membershipSnapshot(JdbcClient jdbc) {
        return jdbc.sql("""
                SELECT CONCAT_WS(':', resident_id, apartment_id, start_date, COALESCE(end_date, 'OPEN'))
                FROM residency_memberships ORDER BY resident_id, start_date
                """).query(String.class).list();
    }

    private String schemaState(Connection connection) throws Exception {
        String sql = Files.readString(MIGRATIONS.resolve("residency_upgrade_state.sql"));
        try (var statement = connection.createStatement(); var result = statement.executeQuery(sql)) {
            assertThat(result.next()).isTrue();
            return result.getString("residency_schema_state");
        }
    }

    private void apply(Connection connection, String migration) {
        ScriptUtils.executeSqlScript(connection, new FileSystemResource(MIGRATIONS.resolve(migration)));
    }
}
