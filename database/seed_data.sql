-- ============================================================================
-- SEED DATA FOR BLUEMOON APARTMENT FEE MANAGEMENT SYSTEM (v1.0 & v2.0)
-- ============================================================================

USE bluemoon_db;

-- 1. Tài khoản Ban quản trị (Mật khẩu mẫu đều là: 123456 - đã hash BCrypt)
INSERT INTO users (username, password_hash, full_name, email, phone, role, is_active) VALUES
('admin', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'Nguyễn Văn An', 'admin@bluemoon.vn', '0901234567', 'ADMIN', TRUE),
('ketoan1', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'Trần Thị Bình', 'ketoan1@bluemoon.vn', '0902345678', 'ACCOUNTANT', TRUE),
('bql01', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'Lê Hoàng Cường', 'bql01@bluemoon.vn', '0903456789', 'MANAGER', TRUE);

-- 2. Danh sách Căn hộ (ENUM: 'KIOT', 'RESIDENTIAL', 'PENTHOUSE' | 'OCCUPIED', 'VACANT')
INSERT INTO apartments (apartment_code, floor, area_m2, apartment_type, status, owner_name, owner_phone) VALUES
('K01', 1, 55.00, 'KIOT', 'OCCUPIED', 'Nguyễn Văn Thành', '0912000111'),
('P0501', 5, 65.50, 'RESIDENTIAL', 'OCCUPIED', 'Phạm Minh Tuấn', '0912111222'),
('P1002', 10, 82.00, 'RESIDENTIAL', 'OCCUPIED', 'Nguyễn Thị Hương', '0912333444'),
('P1505', 15, 95.00, 'RESIDENTIAL', 'OCCUPIED', 'Trần Quốc Bảo', '0912555666'),
('P2008', 20, 75.00, 'RESIDENTIAL', 'OCCUPIED', 'Hoàng Thu Trang', '0912777888'),
('P2503', 25, 110.50, 'RESIDENTIAL', 'OCCUPIED', 'Đặng Văn Hùng', '0912999000'),
('PH01', 30, 160.00, 'PENTHOUSE', 'VACANT', NULL, NULL);

-- 3. Danh sách Nhân khẩu / Cư dân (ENUM: 'NAM', 'NU', 'KHAC' | 'THUONG_TRU', 'TAM_TRU', 'TAM_VANG', 'DA_CHUYEN_DI')
INSERT INTO residents (apartment_id, full_name, date_of_birth, gender, cccd, phone, relationship_to_owner, residency_status, move_in_date) VALUES
(1, 'Nguyễn Văn Thành', '1980-03-10', 'NAM', '001080099111', '0912000111', 'Chủ hộ', 'THUONG_TRU', '2022-08-01'),
(2, 'Phạm Minh Tuấn', '1985-04-12', 'NAM', '001085012345', '0912111222', 'Chủ hộ', 'THUONG_TRU', '2023-01-15'),
(2, 'Lê Thị Mai', '1988-09-20', 'NU', '001188054321', '0912111223', 'Vợ', 'THUONG_TRU', '2023-01-15'),
(2, 'Phạm Gia Huy', '2015-06-10', 'NAM', NULL, NULL, 'Con', 'THUONG_TRU', '2023-01-15'),
(3, 'Nguyễn Thị Hương', '1990-11-05', 'NU', '030190011223', '0912333444', 'Chủ hộ', 'THUONG_TRU', '2023-03-01'),
(3, 'Vũ Đức Anh', '1989-02-18', 'NAM', '030089044556', '0912333445', 'Chồng', 'TAM_VANG', '2023-03-01'),
(4, 'Trần Quốc Bảo', '1978-07-25', 'NAM', '036078077889', '0912555666', 'Chủ hộ', 'THUONG_TRU', '2022-10-10'),
(5, 'Hoàng Thu Trang', '1995-12-30', 'NU', '001195099887', '0912777888', 'Chủ hộ', 'THUONG_TRU', '2024-02-01'),
(5, 'Ngô Lan Anh', '1998-05-14', 'NU', '034198066554', '0987654321', 'Bạn ở ghép', 'TAM_TRU', '2025-09-01'),
(6, 'Đặng Văn Hùng', '1982-08-19', 'NAM', '031082033221', '0912999000', 'Chủ hộ', 'THUONG_TRU', '2023-06-20');

-- 4. Lịch sử biến đổi nhân khẩu (ENUM: 'TAM_TRU', 'TAM_VANG', 'CHUYEN_DEN', 'CHUYEN_DI')
INSERT INTO residency_logs (resident_id, change_type, start_date, end_date, reason) VALUES
(6, 'TAM_VANG', '2026-11-01', '2027-02-01', 'Đi công tác dài hạn tại Nhật Bản'),
(9, 'TAM_TRU', '2025-09-01', '2026-09-01', 'Đăng ký tạm trú làm việc tại Hà Nội');

-- 5. Danh mục các loại khoản thu (ENUM: 'BAT_BUOC', 'TU_NGUYEN', 'GUI_XE', 'TIEN_ICH')
INSERT INTO fee_types (name, category, unit_price, unit, description, is_active) VALUES
('Phí dịch vụ chung cư', 'BAT_BUOC', 5000.00, 'VND/m2/thang', 'Phí vệ sinh, an ninh, chiếu sáng công cộng (2.500 - 16.500đ/m2)', TRUE),
('Phí quản lý vận hành', 'BAT_BUOC', 7000.00, 'VND/m2/thang', 'Phí quản lý vận hành tòa nhà chung cư BlueMoon', TRUE),
('Phí gửi xe máy', 'GUI_XE', 70000.00, 'VND/xe/thang', 'Phí trông giữ xe máy theo tháng (v2.0)', TRUE),
('Phí gửi ô tô', 'GUI_XE', 1200000.00, 'VND/xe/thang', 'Phí trông giữ xe ô tô dưới hầm theo tháng (v2.0)', TRUE),
('Quỹ Vì người nghèo', 'TU_NGUYEN', 0.00, 'Tự nguyện', 'Đóng góp ủng hộ quỹ vì người nghèo địa phương', TRUE),
('Quỹ Khuyến học BlueMoon', 'TU_NGUYEN', 0.00, 'Tự nguyện', 'Quỹ khen thưởng học sinh giỏi con em cư dân', TRUE);

-- 6. Đợt thu phí (Tự động lấy đúng ID từ fee_types và users)
INSERT INTO fee_campaigns (fee_type_id, title, billing_month, billing_year, start_date, due_date, created_by) VALUES
((SELECT id FROM fee_types WHERE name = 'Phí dịch vụ chung cư' LIMIT 1), 'Thu phí dịch vụ chung cư Tháng 11/2026', 11, 2026, '2026-11-01', '2026-11-15', (SELECT id FROM users WHERE username = 'admin' LIMIT 1)),
((SELECT id FROM fee_types WHERE name = 'Phí quản lý vận hành' LIMIT 1), 'Thu phí quản lý vận hành Tháng 11/2026', 11, 2026, '2026-11-01', '2026-11-15', (SELECT id FROM users WHERE username = 'admin' LIMIT 1)),
((SELECT id FROM fee_types WHERE name = 'Phí dịch vụ chung cư' LIMIT 1), 'Thu phí dịch vụ chung cư Tháng 12/2026', 12, 2026, '2026-12-01', '2026-12-15', (SELECT id FROM users WHERE username = 'ketoan1' LIMIT 1)),
((SELECT id FROM fee_types WHERE name = 'Phí quản lý vận hành' LIMIT 1), 'Thu phí quản lý vận hành Tháng 12/2026', 12, 2026, '2026-12-01', '2026-12-15', (SELECT id FROM users WHERE username = 'ketoan1' LIMIT 1)),
((SELECT id FROM fee_types WHERE name = 'Quỹ Vì người nghèo' LIMIT 1), 'Đợt vận động ủng hộ Quỹ Vì người nghèo cuối năm 2026', 12, 2026, '2026-12-01', '2026-12-25', (SELECT id FROM users WHERE username = 'admin' LIMIT 1));

-- 7. Lịch sử nộp phí (Tự động lấy đúng ID từ apartments, fee_campaigns và users)
INSERT INTO payments (apartment_id, campaign_id, amount_due, amount_paid, status, payment_date, payer_name, collected_by, note) VALUES
-- Đợt 1: Phí dịch vụ T11/2026
((SELECT id FROM apartments WHERE apartment_code = 'P0501' LIMIT 1), (SELECT id FROM fee_campaigns WHERE title = 'Thu phí dịch vụ chung cư Tháng 11/2026' LIMIT 1), 327500.00, 327500.00, 'DA_NOP', '2026-11-05 10:00:00', 'Phạm Minh Tuấn', (SELECT id FROM users WHERE username = 'ketoan1' LIMIT 1), 'Chuyển khoản ngân hàng'),
((SELECT id FROM apartments WHERE apartment_code = 'P1002' LIMIT 1), (SELECT id FROM fee_campaigns WHERE title = 'Thu phí dịch vụ chung cư Tháng 11/2026' LIMIT 1), 410000.00, 410000.00, 'DA_NOP', '2026-11-08 15:20:00', 'Nguyễn Thị Hương', (SELECT id FROM users WHERE username = 'ketoan1' LIMIT 1), 'Nộp tiền mặt tại quầy'),
((SELECT id FROM apartments WHERE apartment_code = 'P1505' LIMIT 1), (SELECT id FROM fee_campaigns WHERE title = 'Thu phí dịch vụ chung cư Tháng 11/2026' LIMIT 1), 475000.00, 475000.00, 'DA_NOP', '2026-11-10 08:45:00', 'Trần Quốc Bảo', (SELECT id FROM users WHERE username = 'ketoan1' LIMIT 1), NULL),

-- Đợt 3: Phí dịch vụ T12/2026
((SELECT id FROM apartments WHERE apartment_code = 'P0501' LIMIT 1), (SELECT id FROM fee_campaigns WHERE title = 'Thu phí dịch vụ chung cư Tháng 12/2026' LIMIT 1), 327500.00, 327500.00, 'DA_NOP', '2026-12-02 11:10:00', 'Lê Thị Mai', (SELECT id FROM users WHERE username = 'ketoan1' LIMIT 1), 'Đóng sớm tháng 12'),
((SELECT id FROM apartments WHERE apartment_code = 'P1002' LIMIT 1), (SELECT id FROM fee_campaigns WHERE title = 'Thu phí dịch vụ chung cư Tháng 12/2026' LIMIT 1), 410000.00, 0.00, 'CHUA_NOP', NULL, NULL, NULL, NULL),
((SELECT id FROM apartments WHERE apartment_code = 'P1505' LIMIT 1), (SELECT id FROM fee_campaigns WHERE title = 'Thu phí dịch vụ chung cư Tháng 12/2026' LIMIT 1), 475000.00, 200000.00, 'NOP_MOT_PHAN', '2026-12-03 16:00:00', 'Trần Quốc Bảo', (SELECT id FROM users WHERE username = 'ketoan1' LIMIT 1), 'Đóng trước một phần'),
((SELECT id FROM apartments WHERE apartment_code = 'P2008' LIMIT 1), (SELECT id FROM fee_campaigns WHERE title = 'Thu phí dịch vụ chung cư Tháng 12/2026' LIMIT 1), 375000.00, 0.00, 'CHUA_NOP', NULL, NULL, NULL, NULL),

-- Đợt 5: Đóng góp tự nguyện Quỹ Vì người nghèo
((SELECT id FROM apartments WHERE apartment_code = 'P0501' LIMIT 1), (SELECT id FROM fee_campaigns WHERE title = 'Đợt vận động ủng hộ Quỹ Vì người nghèo cuối năm 2026' LIMIT 1), 0.00, 500000.00, 'DA_NOP', '2026-12-02 11:12:00', 'Lê Thị Mai', (SELECT id FROM users WHERE username = 'ketoan1' LIMIT 1), 'Ủng hộ quỹ tự nguyện'),
((SELECT id FROM apartments WHERE apartment_code = 'P1505' LIMIT 1), (SELECT id FROM fee_campaigns WHERE title = 'Đợt vận động ủng hộ Quỹ Vì người nghèo cuối năm 2026' LIMIT 1), 0.00, 1000000.00, 'DA_NOP', '2026-12-03 16:05:00', 'Trần Quốc Bảo', (SELECT id FROM users WHERE username = 'ketoan1' LIMIT 1), 'Gia đình ủng hộ');

-- ==========================================
-- DỮ LIỆU MỞ RỘNG CHO PHIÊN BẢN v2.0
-- ==========================================

-- 8. Phương tiện gửi xe (ENUM: 'XE_MAY', 'O_TO' | 'ACTIVE', 'INACTIVE')
INSERT INTO vehicles (apartment_id, license_plate, vehicle_type, owner_name, registered_date, status) VALUES
(2, '29A-123.45', 'O_TO', 'Phạm Minh Tuấn', '2023-02-01', 'ACTIVE'),
(2, '29B1-456.78', 'XE_MAY', 'Lê Thị Mai', '2023-02-01', 'ACTIVE'),
(3, '29D2-789.10', 'XE_MAY', 'Nguyễn Thị Hương', '2023-03-05', 'ACTIVE'),
(4, '30H-555.88', 'O_TO', 'Trần Quốc Bảo', '2022-10-15', 'ACTIVE'),
(4, '29E1-222.33', 'XE_MAY', 'Trần Quốc Bảo', '2023-05-10', 'ACTIVE'),
(6, '30K-999.99', 'O_TO', 'Đặng Văn Hùng', '2023-07-01', 'ACTIVE');

-- 9. Hóa đơn thu hộ Điện / Nước / Internet (ENUM: 'DIEN', 'NUOC', 'INTERNET' | 'CHUA_NOP', 'DA_NOP')
INSERT INTO utility_bills (apartment_id, utility_type, billing_month, billing_year, amount, status, payment_date) VALUES
(2, 'DIEN', 12, 2026, 850000.00, 'DA_NOP', '2026-12-03 09:30:00'),
(2, 'NUOC', 12, 2026, 180000.00, 'DA_NOP', '2026-12-03 09:30:00'),
(2, 'INTERNET', 12, 2026, 220000.00, 'CHUA_NOP', NULL),
(3, 'DIEN', 12, 2026, 620000.00, 'CHUA_NOP', NULL),
(3, 'NUOC', 12, 2026, 145000.00, 'CHUA_NOP', NULL),
(4, 'DIEN', 12, 2026, 1150000.00, 'DA_NOP', '2026-12-04 14:15:00');
