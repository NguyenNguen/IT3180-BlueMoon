-- Data only. Run on SCHEMA_COMPLETE with application writes paused.
-- Keep any existing membership history. Re-running inserts only newly verifiable profiles.
INSERT INTO residency_memberships (resident_id, apartment_id, start_date, end_date)
SELECT r.id, r.apartment_id, r.move_in_date, r.move_out_date
FROM residents r
WHERE r.move_in_date >= '1000-01-01'
  AND (r.date_of_birth IS NULL OR r.date_of_birth <= r.move_in_date)
  AND (
      (r.residency_status IN ('THUONG_TRU', 'TAM_TRU', 'TAM_VANG') AND r.move_out_date IS NULL)
      OR (r.residency_status IN ('DA_CHUYEN_DI', 'DA_KHAI_TU') AND r.move_out_date > r.move_in_date)
  )
  AND NOT EXISTS (SELECT 1 FROM residency_memberships m WHERE m.resident_id = r.id)
  AND NOT EXISTS (
      SELECT 1
      FROM residency_logs l
      WHERE l.resident_id = r.id AND l.start_date >= r.move_in_date
        AND (r.move_out_date IS NULL OR l.start_date < r.move_out_date)
        AND (l.change_type IN ('CHUYEN_DI', 'KHAI_TU')
             OR (l.start_date > r.move_in_date AND l.change_type IN ('CHUYEN_DEN', 'CHUYEN_CAN')))
  )
ORDER BY r.id;

SELECT ROW_COUNT() AS memberships_inserted;
