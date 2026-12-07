-- Apply in the selected BlueMoon database after schema.sql and before enabling residency services.
-- Preserve legacy end_date values. Only linked events represent confirmed absences and returns.
ALTER TABLE residency_logs
    MODIFY change_type ENUM('TAM_TRU', 'TAM_VANG', 'CHUYEN_DEN', 'CHUYEN_DI', 'QUAY_VE') NOT NULL,
    ADD INDEX idx_residency_logs_history (resident_id, created_at DESC, id DESC);

CREATE TABLE residency_absences (
    departure_log_id BIGINT PRIMARY KEY,
    expected_return_date DATE,
    return_log_id BIGINT UNIQUE,
    CONSTRAINT fk_absence_departure FOREIGN KEY (departure_log_id) REFERENCES residency_logs(id),
    CONSTRAINT fk_absence_return FOREIGN KEY (return_log_id) REFERENCES residency_logs(id)
);
