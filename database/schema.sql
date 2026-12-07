-- 1. Tạo Database hỗ trợ đầy đủ tiếng Việt
CREATE DATABASE IF NOT EXISTS bluemoon_db
CHARACTER SET utf8mb4
COLLATE utf8mb4_unicode_ci;

USE bluemoon_db;

-- 2. Bảng tài khoản Ban quản trị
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

-- 4. Bảng Nhân khẩu / Cư dân
CREATE TABLE residents (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    apartment_id BIGINT NOT NULL,
    full_name VARCHAR(100) NOT NULL,
    date_of_birth DATE,
    gender ENUM('NAM', 'NU', 'KHAC'),
    cccd VARCHAR(20) UNIQUE,
    phone VARCHAR(20),
    relationship_to_owner VARCHAR(50),          -- VD: Chủ hộ, Vợ, Con...
    residency_status ENUM('THUONG_TRU', 'TAM_TRU', 'TAM_VANG', 'DA_CHUYEN_DI') DEFAULT 'THUONG_TRU',
    move_in_date DATE,
    move_out_date DATE,
    CONSTRAINT fk_resident_apartment FOREIGN KEY (apartment_id) REFERENCES apartments(id) ON DELETE CASCADE
);

-- 5. Bảng Biến đổi nhân khẩu (Tạm trú / Tạm vắng / Chuyển đi - đến)
CREATE TABLE residency_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    resident_id BIGINT NOT NULL,
    change_type ENUM('TAM_TRU', 'TAM_VANG', 'CHUYEN_DEN', 'CHUYEN_DI') NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE,
    reason TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_log_resident FOREIGN KEY (resident_id) REFERENCES residents(id) ON DELETE CASCADE
);

-- 6. Bảng Danh mục các khoản thu
CREATE TABLE fee_types (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    category ENUM('BAT_BUOC', 'TU_NGUYEN', 'GUI_XE', 'TIEN_ICH') NOT NULL,
    unit_price DECIMAL(12, 2) DEFAULT 0,        -- Đơn giá (theo m2 hoặc theo xe; tự nguyện = 0)
    unit VARCHAR(50),                           -- VD: 'VND/m2/thang', 'VND/xe/thang', 'Tự nguyện'
    description TEXT,
    is_active BOOLEAN DEFAULT TRUE
);

-- 7. Bảng Đợt thu / Kỳ thu
CREATE TABLE fee_campaigns (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    fee_type_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,                -- VD: "Phí quản lý Tháng 12/2026"
    unit_price DECIMAL(12, 2) NOT NULL DEFAULT 0, -- Lưu cứng đơn giá tại thời điểm tạo đợt thu
    billing_month INT,                          -- 1-12 (NULL nếu là quỹ tự nguyện theo năm/đợt)
    billing_year INT NOT NULL,
    start_date DATE NOT NULL,
    due_date DATE,
    created_by BIGINT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_campaign_fee_type FOREIGN KEY (fee_type_id) REFERENCES fee_types(id),
    CONSTRAINT fk_campaign_user FOREIGN KEY (created_by) REFERENCES users(id)
);

-- 8. Bảng Thu phí / Đóng góp của từng hộ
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

-- ==========================================
-- CÁC BẢNG MỞ RỘNG CHO PHIÊN BẢN v2.0
-- ==========================================

-- 9. Bảng Phương tiện gửi xe (Xe máy / Ô tô)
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

-- 10. Bảng Thu hộ Điện, Nước, Internet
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