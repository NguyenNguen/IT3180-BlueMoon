-- Read-only. Run after backfill. The results identify rows without disclosing personal details.
SELECT r.id AS resident_id, r.apartment_id, r.residency_status, r.move_in_date, r.move_out_date,
       CASE
           WHEN r.move_in_date IS NULL OR r.move_in_date < '1000-01-01' THEN 'MISSING_START_DATE'
           WHEN r.residency_status IS NULL THEN 'MISSING_RESIDENCY_STATUS'
           WHEN r.date_of_birth > r.move_in_date
                OR (r.residency_status IN ('THUONG_TRU', 'TAM_TRU', 'TAM_VANG') AND r.move_out_date IS NOT NULL)
                OR (r.residency_status IN ('DA_CHUYEN_DI', 'DA_KHAI_TU')
                    AND (r.move_out_date IS NULL OR r.move_out_date <= r.move_in_date))
           THEN 'INCONSISTENT_DATES'
           ELSE 'REVIEW_PROFILE_AND_HISTORY'
       END AS review_reason
FROM residents r
WHERE NOT EXISTS (SELECT 1 FROM residency_memberships m WHERE m.resident_id = r.id)
ORDER BY r.id;

SELECT r.id AS resident_id, r.apartment_id, 'LEGACY_ABSENT_STATUS' AS review_reason
FROM residents r
WHERE r.residency_status = 'TAM_VANG'
ORDER BY r.id;

SELECT l.id AS log_id, l.resident_id, l.change_type, l.start_date, l.end_date AS original_end_date,
       l.apartment_id IS NULL AS missing_source_apartment,
       l.recorded_by IS NULL AS missing_recorded_by,
       (l.change_type = 'TAM_VANG' AND a.departure_log_id IS NULL) AS unlinked_absence
FROM residency_logs l
LEFT JOIN residency_absences a ON a.departure_log_id = l.id
WHERE l.apartment_id IS NULL OR l.recorded_by IS NULL
   OR (l.change_type = 'TAM_VANG' AND a.departure_log_id IS NULL)
ORDER BY l.id;
