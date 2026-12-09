-- Apply after 001 in the selected BlueMoon database.
ALTER TABLE residents
    MODIFY residency_status ENUM('THUONG_TRU', 'TAM_TRU', 'TAM_VANG', 'DA_CHUYEN_DI', 'DA_KHAI_TU')
        DEFAULT 'THUONG_TRU',
    ADD COLUMN intake_key CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL,
    ADD UNIQUE KEY uq_resident_intake_key (intake_key);

ALTER TABLE residency_logs
    MODIFY change_type ENUM('TAM_TRU', 'TAM_VANG', 'CHUYEN_DEN', 'CHUYEN_DI', 'QUAY_VE',
        'CHUYEN_CAN', 'KHAI_TU') NOT NULL,
    ADD COLUMN apartment_id BIGINT NULL,
    ADD COLUMN destination_apartment_id BIGINT NULL,
    ADD COLUMN recorded_by BIGINT NULL,
    ADD CONSTRAINT fk_residency_log_apartment FOREIGN KEY (apartment_id) REFERENCES apartments(id),
    ADD CONSTRAINT fk_residency_log_destination FOREIGN KEY (destination_apartment_id) REFERENCES apartments(id),
    ADD CONSTRAINT fk_residency_log_actor FOREIGN KEY (recorded_by) REFERENCES users(id),
    ADD INDEX idx_residency_log_apartment (apartment_id, created_at DESC, id DESC),
    ADD INDEX idx_residency_log_destination (destination_apartment_id, created_at DESC, id DESC),
    ADD INDEX idx_residency_log_effective (resident_id, start_date, change_type);

ALTER TABLE residency_absences
    ADD COLUMN termination_log_id BIGINT NULL UNIQUE,
    ADD CONSTRAINT fk_absence_termination FOREIGN KEY (termination_log_id) REFERENCES residency_logs(id),
    ADD CONSTRAINT chk_absence_single_close CHECK (return_log_id IS NULL OR termination_log_id IS NULL);

CREATE TABLE residency_memberships (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    resident_id BIGINT NOT NULL,
    apartment_id BIGINT NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE,
    open_resident_id BIGINT GENERATED ALWAYS AS (IF(end_date IS NULL, resident_id, NULL)) VIRTUAL,
    CONSTRAINT fk_membership_resident FOREIGN KEY (resident_id) REFERENCES residents(id) ON DELETE CASCADE,
    CONSTRAINT fk_membership_apartment FOREIGN KEY (apartment_id) REFERENCES apartments(id),
    CONSTRAINT chk_membership_dates CHECK (end_date IS NULL OR end_date > start_date),
    UNIQUE KEY uq_membership_open (open_resident_id),
    INDEX idx_membership_apartment_dates (apartment_id, start_date, end_date),
    INDEX idx_membership_resident_dates (resident_id, start_date, end_date)
);

-- Import only coherent intervals recorded on the legacy profile.
-- Legacy log rows retain their original values and unknown apartment/actor.
INSERT INTO residency_memberships (resident_id, apartment_id, start_date, end_date)
SELECT id, apartment_id, move_in_date, move_out_date
FROM residents
WHERE move_in_date IS NOT NULL
  AND ((residency_status = 'DA_CHUYEN_DI' AND move_out_date > move_in_date)
       OR (COALESCE(residency_status, 'THUONG_TRU') NOT IN ('DA_CHUYEN_DI', 'DA_KHAI_TU')
           AND move_out_date IS NULL));
