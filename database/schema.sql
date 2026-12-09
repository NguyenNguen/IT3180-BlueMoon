-- 1. Tạo Database hỗ trợ đầy đủ tiếng Việt
-- (Nếu muốn xóa sạch DB cũ để tạo mới hoàn toàn, bỏ dấu -- ở dòng dưới)
-- DROP DATABASE IF EXISTS bluemoon_db;

CREATE DATABASE IF NOT EXISTS bluemoon_db
CHARACTER SET utf8mb4
COLLATE utf8mb4_unicode_ci;

USE bluemoon_db;

-- 2. Bảng Tài khoản Ban quản trị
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

-- 3. Bảng Căn hộ / Hộ gia đình
CREATE TABLE apartments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    apartment_code VARCHAR(20) NOT NULL UNIQUE, -- VD: P1001, K01, PH01
    floor INT NOT NULL,
    area_m2 DECIMAL(8, 2) NOT NULL,             -- Dùng để nhân đơn giá phí dịch vụ & quản lý
    apartment_type ENUM('KIOT', 'RESIDENTIAL', 'PENTHOUSE') DEFAULT 'RESIDENTIAL',
    status ENUM('OCCUPIED', 'VACANT') DEFAULT 'OCCUPIED',
    owner_name VARCHAR(100),
    owner_phone VARCHAR(20),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 4. Bảng Nhân khẩu / Cư dân (đã tích hợp DA_KHAI_TU & intake_key)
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

-- 5. Bảng Biến đổi nhân khẩu (đủ 7 loại sự kiện, căn hộ nguồn/đích, người ghi nhận & index)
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

-- 6. Bảng Theo dõi vòng đời tạm vắng (liên kết sự kiện đi - về / kết thúc)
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

-- 7. Bảng Lịch sử giai đoạn cư trú tại căn hộ (tối đa 1 bản ghi đang mở mỗi cư dân)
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

-- 8. Bảng Danh mục các khoản thu
CREATE TABLE fee_types (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    category ENUM('BAT_BUOC', 'TU_NGUYEN', 'GUI_XE', 'TIEN_ICH') NOT NULL,
    parking_vehicle_type ENUM('XE_MAY', 'O_TO') NULL, -- Chỉ dùng cho GUI_XE
    unit_price DECIMAL(12, 2) DEFAULT 0,        -- Đơn giá (theo m2 hoặc theo xe; tự nguyện = 0)
    unit VARCHAR(50),                           -- VD: 'VND/m2/thang', 'VND/xe/thang', 'Tự nguyện'
    description TEXT,
    is_active BOOLEAN DEFAULT TRUE
);

-- 9. Bảng Đợt thu / Kỳ thu
CREATE TABLE fee_campaigns (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    fee_type_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,                -- VD: "Phí quản lý Tháng 11/2026"
    unit_price DECIMAL(12, 2) NOT NULL DEFAULT 0, -- Đóng băng đơn giá tại thời điểm tạo đợt thu
    billing_month INT,                          -- 1-12 (NULL nếu là quỹ tự nguyện theo năm/đợt)
    billing_year INT NOT NULL,
    start_date DATE NOT NULL,
    due_date DATE,
    created_by BIGINT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_campaign_fee_type FOREIGN KEY (fee_type_id) REFERENCES fee_types(id),
    CONSTRAINT fk_campaign_user FOREIGN KEY (created_by) REFERENCES users(id)
);

-- 10. Bảng Thu phí / Đóng góp của từng hộ
CREATE TABLE payments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    apartment_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    amount_due DECIMAL(12, 2) DEFAULT 0,        -- Số tiền phải đóng (0 nếu là quỹ tự nguyện)
    amount_paid DECIMAL(12, 2) DEFAULT 0,       -- Số tiền thực tế đã đóng
    status ENUM('CHUA_NOP', 'NOP_MOT_PHAN', 'DA_NOP') DEFAULT 'CHUA_NOP',
    payment_date DATETIME,
    payer_name VARCHAR(100),                    -- Tên người trực tiếp nộp tiền
    collected_by BIGINT,                        -- Thành viên BQT thu tiền
    note TEXT,
    CONSTRAINT fk_payment_apartment FOREIGN KEY (apartment_id) REFERENCES apartments(id),
    CONSTRAINT fk_payment_campaign FOREIGN KEY (campaign_id) REFERENCES fee_campaigns(id),
    CONSTRAINT fk_payment_collector FOREIGN KEY (collected_by) REFERENCES users(id),
    UNIQUE KEY uq_apartment_campaign (apartment_id, campaign_id)
);

-- 11. Bảng Phương tiện gửi xe (Xe máy / Ô tô)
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

-- 12. Bảng Thu hộ Điện, Nước, Internet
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
