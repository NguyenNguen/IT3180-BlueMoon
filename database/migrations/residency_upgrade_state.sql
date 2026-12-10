-- Read-only. Select the target database before running this script.
-- Compare the known pre-001, post-001 and complete schema shapes before any ALTER TABLE.
WITH schema_columns AS (
    SELECT table_name, column_name, column_type
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
), markers AS (
    SELECT
        (SELECT COUNT(DISTINCT table_name) FROM schema_columns
         WHERE table_name IN ('users', 'apartments', 'residents', 'residency_logs', 'fee_types',
                              'fee_campaigns', 'payments', 'vehicles', 'utility_bills')) AS base_tables,
        (SELECT COUNT(*) FROM schema_columns
         WHERE (table_name = 'users' AND column_name IN ('role', 'is_active'))
            OR (table_name = 'residents' AND column_name IN ('apartment_id', 'move_in_date', 'move_out_date'))
            OR (table_name = 'residency_logs' AND column_name IN ('resident_id', 'start_date', 'end_date'))
            OR (table_name = 'fee_campaigns' AND column_name = 'unit_price')) AS base_columns,
        (SELECT column_type FROM schema_columns
         WHERE table_name = 'residents' AND column_name = 'residency_status') AS resident_status,
        (SELECT column_type FROM schema_columns
         WHERE table_name = 'residency_logs' AND column_name = 'change_type') AS event_type,
        (SELECT COUNT(*) FROM schema_columns
         WHERE table_name = 'residency_absences'
           AND column_name IN ('departure_log_id', 'expected_return_date', 'return_log_id')) AS absence_columns,
        (SELECT COUNT(*) FROM schema_columns
         WHERE table_name = 'residency_absences') AS absence_size,
        (SELECT COUNT(*) FROM schema_columns
         WHERE (table_name = 'residents' AND column_name = 'intake_key')
            OR (table_name = 'residency_logs' AND column_name IN ('apartment_id', 'destination_apartment_id', 'recorded_by'))
            OR (table_name = 'residency_absences' AND column_name = 'termination_log_id')
            OR (table_name = 'residency_memberships'
                AND column_name IN ('id', 'resident_id', 'apartment_id', 'start_date', 'end_date', 'open_resident_id'))
        ) AS columns_002,
        (SELECT COUNT(DISTINCT index_name) FROM information_schema.statistics
         WHERE table_schema = DATABASE() AND table_name = 'residency_logs'
           AND index_name = 'idx_residency_logs_history') AS history_index,
        (SELECT COUNT(DISTINCT index_name) FROM information_schema.statistics
         WHERE table_schema = DATABASE() AND (
            (table_name = 'residents' AND index_name = 'uq_resident_intake_key' AND non_unique = 0)
            OR (table_name = 'residency_logs' AND index_name IN (
                'idx_residency_log_apartment', 'idx_residency_log_destination', 'idx_residency_log_effective'))
            OR (table_name = 'residency_memberships' AND index_name = 'uq_membership_open' AND non_unique = 0)
            OR (table_name = 'residency_memberships' AND index_name IN (
                'idx_membership_apartment_dates', 'idx_membership_resident_dates'))
         )) AS indexes_002,
        (SELECT COUNT(*) FROM information_schema.table_constraints
         WHERE constraint_schema = DATABASE() AND table_name = 'residency_absences'
           AND constraint_name IN ('fk_absence_departure', 'fk_absence_return')) AS constraints_001,
        (SELECT COUNT(*) FROM information_schema.table_constraints
         WHERE constraint_schema = DATABASE() AND (
            (table_name = 'residency_absences' AND constraint_name IN (
                'fk_absence_termination', 'chk_absence_single_close'))
            OR (table_name = 'residency_logs' AND constraint_name IN (
                'fk_residency_log_apartment', 'fk_residency_log_destination', 'fk_residency_log_actor'))
            OR (table_name = 'residency_memberships' AND constraint_name IN (
                'fk_membership_resident', 'fk_membership_apartment', 'chk_membership_dates'))
         )) AS constraints_002
)
SELECT DATABASE() AS database_name,
       CASE
           WHEN base_tables <> 9 OR base_columns <> 9 THEN 'UNSUPPORTED_OR_INCOMPLETE'
           WHEN resident_status = 'enum(''THUONG_TRU'',''TAM_TRU'',''TAM_VANG'',''DA_CHUYEN_DI'')'
                AND columns_002 = 0 AND indexes_002 = 0 AND constraints_002 = 0
           THEN CASE
               WHEN event_type = 'enum(''TAM_TRU'',''TAM_VANG'',''CHUYEN_DEN'',''CHUYEN_DI'')'
                    AND absence_size = 0 AND history_index = 0 AND constraints_001 = 0
               THEN 'BEFORE_001'
               WHEN event_type = 'enum(''TAM_TRU'',''TAM_VANG'',''CHUYEN_DEN'',''CHUYEN_DI'',''QUAY_VE'')'
                    AND absence_size = 3 AND absence_columns = 3 AND history_index = 1 AND constraints_001 = 2
               THEN 'AFTER_001'
               ELSE 'UNSUPPORTED_OR_INCOMPLETE'
           END
           WHEN resident_status = 'enum(''THUONG_TRU'',''TAM_TRU'',''TAM_VANG'',''DA_CHUYEN_DI'',''DA_KHAI_TU'')'
                AND event_type = 'enum(''TAM_TRU'',''TAM_VANG'',''CHUYEN_DEN'',''CHUYEN_DI'',''QUAY_VE'',''CHUYEN_CAN'',''KHAI_TU'')'
                AND absence_size = 4 AND absence_columns = 3 AND history_index = 1 AND constraints_001 = 2
                AND columns_002 = 11 AND indexes_002 = 7 AND constraints_002 = 8
           THEN 'SCHEMA_COMPLETE'
           ELSE 'UNSUPPORTED_OR_INCOMPLETE'
       END AS residency_schema_state,
       resident_status, event_type, absence_size, history_index, constraints_001,
       columns_002, indexes_002, constraints_002
FROM markers;
