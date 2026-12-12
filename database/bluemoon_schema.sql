
DROP DATABASE IF EXISTS bluemoon_db;

CREATE DATABASE bluemoon_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE bluemoon_db;

-- 1. Tài khoản Ban quản trị (User.java)
-- Lưu ý: Tài khoản chờ duyệt khi tự đăng ký có role = NULL, is_active = FALSE.
CREATE TABLE users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(100) UNIQUE,
    phone VARCHAR(20),
    role ENUM('ADMIN', 'MANAGER', 'ACCOUNTANT') DEFAULT 'MANAGER',
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

-- 2. Căn hộ / Hộ gia đình (Apartment.java)
CREATE TABLE apartments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    apartment_code VARCHAR(20) NOT NULL UNIQUE, -- VD: P1001, K01, PH3001
    floor INT NOT NULL,
    area_m2 DECIMAL(8, 2) NOT NULL,             -- Nhân đơn giá phí dịch vụ & quản lý
    apartment_type ENUM('KIOT', 'RESIDENTIAL', 'PENTHOUSE') DEFAULT 'RESIDENTIAL',
    status ENUM('OCCUPIED', 'VACANT') DEFAULT 'OCCUPIED',
    owner_name VARCHAR(100),
    owner_phone VARCHAR(20),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 3. Nhân khẩu / Cư dân (Resident.java — đã gồm migration 002: DA_KHAI_TU & intake_key)
CREATE TABLE residents (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    apartment_id BIGINT NOT NULL,
    full_name VARCHAR(100) NOT NULL,
    date_of_birth DATE,
    gender ENUM('NAM', 'NU', 'KHAC'),
    cccd VARCHAR(20) UNIQUE,
    phone VARCHAR(20),
    relationship_to_owner VARCHAR(50),          -- VD: Chủ hộ, Vợ, Con...
    residency_status ENUM('THUONG_TRU', 'TAM_TRU', 'TAM_VANG', 'DA_CHUYEN_DI', 'DA_KHAI_TU')
        DEFAULT 'THUONG_TRU',
    move_in_date DATE,
    move_out_date DATE,
    intake_key CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NULL,
    CONSTRAINT fk_resident_apartment FOREIGN KEY (apartment_id) REFERENCES apartments(id) ON DELETE CASCADE,
    UNIQUE KEY uq_resident_intake_key (intake_key)
);

-- 4. Lịch sử biến động nhân khẩu (ResidencyLog.java — đã gồm migration 001 & 002)
CREATE TABLE residency_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    resident_id BIGINT NOT NULL,
    apartment_id BIGINT NULL,
    destination_apartment_id BIGINT NULL,
    change_type ENUM('TAM_TRU', 'TAM_VANG', 'CHUYEN_DEN', 'CHUYEN_DI', 'QUAY_VE', 'CHUYEN_CAN', 'KHAI_TU') NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE,
    reason TEXT,
    recorded_by BIGINT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_log_resident FOREIGN KEY (resident_id) REFERENCES residents(id) ON DELETE CASCADE,
    CONSTRAINT fk_residency_log_apartment FOREIGN KEY (apartment_id) REFERENCES apartments(id),
    CONSTRAINT fk_residency_log_destination FOREIGN KEY (destination_apartment_id) REFERENCES apartments(id),
    CONSTRAINT fk_residency_log_actor FOREIGN KEY (recorded_by) REFERENCES users(id),
    INDEX idx_residency_logs_history (resident_id, created_at DESC, id DESC),
    INDEX idx_residency_log_apartment (apartment_id, created_at DESC, id DESC),
    INDEX idx_residency_log_destination (destination_apartment_id, created_at DESC, id DESC),
    INDEX idx_residency_log_effective (resident_id, start_date, change_type)
);

-- 5. Theo dõi vòng đời tạm vắng (ResidencyAbsence.java — đã gồm migration 001 & 002)
CREATE TABLE residency_absences (
    departure_log_id BIGINT PRIMARY KEY,
    expected_return_date DATE,
    return_log_id BIGINT NULL UNIQUE,
    termination_log_id BIGINT NULL UNIQUE,
    CONSTRAINT fk_absence_departure FOREIGN KEY (departure_log_id) REFERENCES residency_logs(id),
    CONSTRAINT fk_absence_return FOREIGN KEY (return_log_id) REFERENCES residency_logs(id),
    CONSTRAINT fk_absence_termination FOREIGN KEY (termination_log_id) REFERENCES residency_logs(id),
    CONSTRAINT chk_absence_single_close CHECK (return_log_id IS NULL OR termination_log_id IS NULL)
);

-- 6. Lịch sử giai đoạn cư trú tại căn hộ (ResidencyMembership.java — migration 002)
-- Mỗi cư dân chỉ có tối đa 1 bản ghi đang mở (end_date IS NULL) nhờ cột ảo open_resident_id.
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

-- 7. Danh mục các khoản thu (FeeType.java — đã gồm migration 004: parking_vehicle_type)
CREATE TABLE fee_types (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    category ENUM('BAT_BUOC', 'TU_NGUYEN', 'GUI_XE', 'TIEN_ICH') NOT NULL,
    parking_vehicle_type ENUM('XE_MAY', 'O_TO') NULL, -- Chỉ dùng khi category = 'GUI_XE'
    unit_price DECIMAL(12, 2) DEFAULT 0,              -- Theo m2 / theo xe; tự nguyện = 0
    unit VARCHAR(50),                                 -- VD: 'VND/m2/thang', 'VND/xe/thang', 'Tự nguyện'
    description TEXT,
    is_active BOOLEAN DEFAULT TRUE
);

-- 8. Đợt thu / Kỳ thu (FeeCampaign.java)
CREATE TABLE fee_campaigns (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    fee_type_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,                      -- VD: "Phí quản lý Tháng 12/2026"
    unit_price DECIMAL(12, 2) NOT NULL DEFAULT 0,     -- Đóng băng đơn giá tại thời điểm tạo đợt thu
    billing_month INT,                                -- 1-12 (NULL nếu quỹ tự nguyện theo năm/đợt)
    billing_year INT NOT NULL,
    start_date DATE NOT NULL,
    due_date DATE,
    created_by BIGINT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_campaign_fee_type FOREIGN KEY (fee_type_id) REFERENCES fee_types(id),
    CONSTRAINT fk_campaign_user FOREIGN KEY (created_by) REFERENCES users(id)
);

-- 9. Công nợ & thu phí từng hộ (Payment.java)
CREATE TABLE payments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    apartment_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    amount_due DECIMAL(12, 2) DEFAULT 0,              -- 0 nếu là quỹ tự nguyện
    amount_paid DECIMAL(12, 2) DEFAULT 0,
    status ENUM('CHUA_NOP', 'NOP_MOT_PHAN', 'DA_NOP') DEFAULT 'CHUA_NOP',
    payment_date DATETIME,
    payer_name VARCHAR(100),
    collected_by BIGINT,
    note TEXT,
    CONSTRAINT fk_payment_apartment FOREIGN KEY (apartment_id) REFERENCES apartments(id),
    CONSTRAINT fk_payment_campaign FOREIGN KEY (campaign_id) REFERENCES fee_campaigns(id),
    CONSTRAINT fk_payment_collector FOREIGN KEY (collected_by) REFERENCES users(id),
    UNIQUE KEY uq_apartment_campaign (apartment_id, campaign_id)
);

-- 10. Phương tiện gửi xe v2.0 (Vehicle.java)
CREATE TABLE vehicles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    apartment_id BIGINT NOT NULL,
    license_plate VARCHAR(20) NOT NULL UNIQUE,
    vehicle_type ENUM('XE_MAY', 'O_TO') NOT NULL,
    owner_name VARCHAR(100),
    registered_date DATE DEFAULT (CURRENT_DATE),
    status ENUM('ACTIVE', 'INACTIVE') DEFAULT 'ACTIVE',
    CONSTRAINT fk_vehicle_apartment FOREIGN KEY (apartment_id) REFERENCES apartments(id) ON DELETE CASCADE
);

-- 11. Hóa đơn thu hộ Điện, Nước, Internet v2.0 (UtilityBill.java)
CREATE TABLE utility_bills (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    apartment_id BIGINT NOT NULL,
    utility_type ENUM('DIEN', 'NUOC', 'INTERNET') NOT NULL,
    billing_month INT NOT NULL,
    billing_year INT NOT NULL,
    amount DECIMAL(12, 2) NOT NULL,
    status ENUM('CHUA_NOP', 'DA_NOP') DEFAULT 'CHUA_NOP',
    payment_date DATETIME,
    CONSTRAINT fk_utility_apartment FOREIGN KEY (apartment_id) REFERENCES apartments(id),
    UNIQUE KEY uq_utility_month (apartment_id, utility_type, billing_month, billing_year)
);

-- Kiểm tra nhanh: phải thấy đủ 11 bảng
SHOW TABLES;
