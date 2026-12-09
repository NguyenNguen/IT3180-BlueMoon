-- Select the existing BlueMoon database and pause application writes before upgrading.
-- MySQL 8 has no ADD COLUMN IF NOT EXISTS. Inspect the selected schema before running DDL.
SET @bluemoon_parking_ddl = IF(
    EXISTS (SELECT 1 FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = 'fee_types' AND column_name = 'parking_vehicle_type'),
    'DO 0',
    'ALTER TABLE fee_types ADD COLUMN parking_vehicle_type ENUM(''XE_MAY'', ''O_TO'') NULL AFTER category'
);
PREPARE bluemoon_parking_column FROM @bluemoon_parking_ddl;
EXECUTE bluemoon_parking_column;
DEALLOCATE PREPARE bluemoon_parking_column;

-- One-time compatibility mapping for legacy labels containing exactly one explicit vehicle group.
-- Keep unknown or mixed labels NULL for review. Never overwrite a classification already recorded.
SET @bluemoon_car_label = '(^|[^[:alnum:]])(ô[[:space:]]+tô|o[[:space:]]+to|oto)([^[:alnum:]]|$)';
SET @bluemoon_motorbike_label = '(^|[^[:alnum:]])(xe[[:space:]]+máy|xe[[:space:]]+may)([^[:alnum:]]|$)';

UPDATE fee_types
SET parking_vehicle_type = CASE
    WHEN REGEXP_LIKE(name COLLATE utf8mb4_0900_as_ci, @bluemoon_car_label)
         = REGEXP_LIKE(name COLLATE utf8mb4_0900_as_ci, @bluemoon_motorbike_label) THEN NULL
    WHEN REGEXP_LIKE(name COLLATE utf8mb4_0900_as_ci, @bluemoon_car_label) THEN 'O_TO'
    ELSE 'XE_MAY'
END
WHERE category = 'GUI_XE' AND parking_vehicle_type IS NULL;

SELECT ft.id, ft.name, COUNT(c.id) AS campaign_count
FROM fee_types ft
LEFT JOIN fee_campaigns c ON c.fee_type_id = ft.id
WHERE ft.category = 'GUI_XE' AND ft.parking_vehicle_type IS NULL
GROUP BY ft.id, ft.name
ORDER BY ft.id;
