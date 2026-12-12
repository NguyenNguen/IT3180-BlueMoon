-- ============================================================================
-- HỆ THỐNG QUẢN LÝ THU PHÍ CHUNG CƯ BLUEMOON (IT3180)
-- FILE 2/2: DỮ LIỆU MẪU (SEED DATA)
-- Chạy ĐÚNG 1 LẦN ngay sau khi chạy xong file bluemoon_schema.sql.
-- ============================================================================

USE bluemoon_db;

-- 1. Tài khoản Ban quản trị
-- Lưu ý: password_hash bên dưới là hash mẫu (không đăng nhập trực tiếp được).
-- Sau khi chạy app, đăng ký 1 tài khoản tạm rồi copy password_hash sang admin/manager1/ketoan1.
INSERT INTO users (username, password_hash, full_name, email, phone, role, is_active) VALUES
('admin',        '$2a$10$7EqJtq98hPqEX7fNZaFWoOhi5E2p8n7Q8m.4pW3xY1y7a.k7y8y8O', 'Nguyễn Văn An',  'admin@bluemoon.vn',   '0901000001', 'ADMIN',      TRUE),
('manager1',     '$2a$10$7EqJtq98hPqEX7fNZaFWoOhi5E2p8n7Q8m.4pW3xY1y7a.k7y8y8O', 'Trần Thị Bình',  'manager@bluemoon.vn', '0901000002', 'MANAGER',    TRUE),
('ketoan1',      '$2a$10$7EqJtq98hPqEX7fNZaFWoOhi5E2p8n7Q8m.4pW3xY1y7a.k7y8y8O', 'Lê Hoàng Cường', 'ketoan@bluemoon.vn',  '0901000003', 'ACCOUNTANT', TRUE),
('pending_user', '$2a$10$7EqJtq98hPqEX7fNZaFWoOhi5E2p8n7Q8m.4pW3xY1y7a.k7y8y8O', 'Phạm Minh Duy',  'pending@bluemoon.vn', '0901000004', 'ACCOUNTANT', FALSE);

-- 2. Căn hộ
INSERT INTO apartments (apartment_code, floor, area_m2, apartment_type, status, owner_name, owner_phone) VALUES
('K01',    1,  45.00,  'KIOT',        'OCCUPIED', 'Hoàng Văn Đức',    '0912000101'), -- id = 1
('P601',   6,  75.50,  'RESIDENTIAL', 'OCCUPIED', 'Nguyễn Minh Quân', '0912000102'), -- id = 2
('P1002',  10, 90.00,  'RESIDENTIAL', 'OCCUPIED', 'Trần Văn Nam',     '0912000103'), -- id = 3
('P1505',  15, 82.00,  'RESIDENTIAL', 'OCCUPIED', 'Lê Thị Hương',     '0912000104'), -- id = 4
('P2008',  20, 68.00,  'RESIDENTIAL', 'VACANT',   NULL,               NULL),         -- id = 5
('PH3001', 30, 160.00, 'PENTHOUSE',   'OCCUPIED', 'Đỗ Quốc Khánh',    '0912000106'); -- id = 6

-- 3. Nhân khẩu
INSERT INTO residents (apartment_id, full_name, date_of_birth, gender, cccd, phone, relationship_to_owner, residency_status, move_in_date, move_out_date) VALUES
(1, 'Hoàng Văn Đức',    '1985-04-12', 'NAM', '001085000101', '0912000101', 'Chủ hộ',     'THUONG_TRU',   '2023-05-01', NULL),         -- id = 1
(2, 'Nguyễn Minh Quân', '1988-09-20', 'NAM', '001088000201', '0912000102', 'Chủ hộ',     'THUONG_TRU',   '2023-06-15', NULL),         -- id = 2
(2, 'Phạm Thu Hà',      '1990-11-05', 'NU',  '001190000202', '0912000202', 'Vợ',         'THUONG_TRU',   '2023-06-15', NULL),         -- id = 3
(2, 'Nguyễn Gia Bảo',   '2016-02-18', 'NAM', '001216000203', NULL,         'Con',        'THUONG_TRU',   '2023-06-15', NULL),         -- id = 4
(3, 'Trần Văn Nam',     '1980-07-09', 'NAM', '001080000301', '0912000103', 'Chủ hộ',     'THUONG_TRU',   '2023-08-01', NULL),         -- id = 5
(3, 'Nguyễn Thị Mai',   '1984-03-22', 'NU',  '001184000302', '0912000302', 'Vợ',         'THUONG_TRU',   '2023-08-01', NULL),         -- id = 6
(3, 'Trần Trung Kiên',  '2006-12-25', 'NAM', '001206000303', '0912000303', 'Con',        'TAM_VANG',     '2023-08-01', NULL),         -- id = 7
(4, 'Lê Thị Hương',     '1992-05-14', 'NU',  '001192000401', '0912000104', 'Chủ hộ',     'THUONG_TRU',   '2024-01-10', NULL),         -- id = 8
(4, 'Vũ Thanh Tùng',    '1995-08-30', 'NAM', '001095000402', '0912000402', 'Khách thuê', 'TAM_TRU',      '2026-09-01', NULL),         -- id = 9
(4, 'Lê Minh Tuấn',     '1996-10-02', 'NAM', '001096000403', '0912000403', 'Em trai',    'DA_CHUYEN_DI', '2024-01-10', '2026-08-15'), -- id = 10
(6, 'Đỗ Quốc Khánh',    '1978-01-15', 'NAM', '001078000601', '0912000106', 'Chủ hộ',     'THUONG_TRU',   '2023-10-01', NULL),         -- id = 11
(6, 'Bùi Ngọc Lan',     '1982-06-27', 'NU',  '001182000602', '0912000602', 'Vợ',         'THUONG_TRU',   '2023-10-01', NULL);         -- id = 12

-- 4. Giai đoạn cư trú tại căn hộ (khớp migration 003) & lịch sử biến động
INSERT INTO residency_memberships (resident_id, apartment_id, start_date, end_date)
SELECT id, apartment_id, move_in_date, move_out_date
FROM residents
WHERE id BETWEEN 1 AND 12;

INSERT INTO residency_logs (resident_id, change_type, start_date, end_date, reason) VALUES
(2,  'CHUYEN_DEN', '2023-06-15', NULL,         'Nhận bàn giao căn hộ P601 và đăng ký thường trú'),
(7,  'TAM_VANG',   '2026-09-05', '2027-06-30', 'Đi học đại học nội trú xa nhà'),
(9,  'TAM_TRU',    '2026-09-01', '2027-08-31', 'Thuê phòng sinh sống và làm việc tại Hà Nội'),
(10, 'CHUYEN_DI',  '2026-08-15', NULL,         'Chuyển công tác vào TP. Hồ Chí Minh');

-- 5. Danh mục loại phí (đã có phân loại parking_vehicle_type của migration 004)
INSERT INTO fee_types (name, category, parking_vehicle_type, unit_price, unit, description, is_active) VALUES
('Phí dịch vụ chung cư',     'BAT_BUOC',  NULL,     6000.00,    'VND/m2/thang', 'Vệ sinh, thu gom rác, bảo dưỡng cảnh quan và an ninh chung cư', TRUE), -- id = 1
('Phí quản lý chung cư',     'BAT_BUOC',  NULL,     7000.00,    'VND/m2/thang', 'Chi phí vận hành và quản lý tòa nhà BlueMoon',                  TRUE), -- id = 2
('Quỹ vì người nghèo',       'TU_NGUYEN', NULL,     0.00,       'Tự nguyện',    'Đóng góp tự nguyện phối hợp UBND phường hỗ trợ hộ khó khăn',    TRUE), -- id = 3
('Quỹ vì biển đảo Việt Nam', 'TU_NGUYEN', NULL,     0.00,       'Tự nguyện',    'Đóng góp tự nguyện hướng về biển đảo quê hương',                TRUE), -- id = 4
('Phí gửi xe máy',           'GUI_XE',    'XE_MAY', 70000.00,   'VND/xe/thang', 'Phí trông giữ xe máy hàng tháng tại tầng hầm (v2.0)',           TRUE), -- id = 5
('Phí gửi ô tô',             'GUI_XE',    'O_TO',   1200000.00, 'VND/xe/thang', 'Phí trông giữ ô tô hàng tháng tại tầng hầm (v2.0)',             TRUE); -- id = 6

-- 6. Các đợt thu phí (đóng băng unit_price tại thời điểm tạo đợt)
INSERT INTO fee_campaigns (fee_type_id, title, unit_price, billing_month, billing_year, start_date, due_date, created_by) VALUES
(1, 'Phí dịch vụ Tháng 12/2026',                 6000.00,    12,   2026, '2026-12-01', '2026-12-15', 1), -- id = 1
(2, 'Phí quản lý Tháng 12/2026',                 7000.00,    12,   2026, '2026-12-01', '2026-12-15', 1), -- id = 2
(3, 'Đợt quyên góp Quỹ vì người nghèo Năm 2026', 0.00,       NULL, 2026, '2026-11-15', '2026-12-31', 2), -- id = 3
(4, 'Đợt quyên góp Quỹ vì biển đảo VN Năm 2026', 0.00,       NULL, 2026, '2026-11-20', '2026-12-31', 2), -- id = 4
(5, 'Phí gửi xe máy Tháng 12/2026',              70000.00,   12,   2026, '2026-12-01', '2026-12-15', 3), -- id = 5
(6, 'Phí gửi ô tô Tháng 12/2026',                1200000.00, 12,   2026, '2026-12-01', '2026-12-15', 3); -- id = 6

-- 7. Phương tiện gửi xe (v2.0)
INSERT INTO vehicles (apartment_id, license_plate, vehicle_type, owner_name, registered_date, status) VALUES
(1, '29E1-123.45', 'XE_MAY', 'Hoàng Văn Đức',    '2023-05-05', 'ACTIVE'),
(2, '29B2-456.78', 'XE_MAY', 'Nguyễn Minh Quân', '2023-06-20', 'ACTIVE'),
(2, '29B2-456.79', 'XE_MAY', 'Phạm Thu Hà',      '2023-06-20', 'ACTIVE'),
(3, '29C1-789.01', 'XE_MAY', 'Nguyễn Thị Mai',   '2023-08-05', 'ACTIVE'),
(3, '30K-112.23',  'O_TO',   'Trần Văn Nam',     '2024-02-10', 'ACTIVE'),
(4, '29D1-334.45', 'XE_MAY', 'Lê Thị Hương',     '2024-01-15', 'ACTIVE'),
(4, '29D1-999.00', 'XE_MAY', 'Lê Minh Tuấn',     '2024-01-15', 'INACTIVE'),
(6, '29H1-888.68', 'XE_MAY', 'Bùi Ngọc Lan',     '2023-10-05', 'ACTIVE'),
(6, '30H-686.86',  'O_TO',   'Đỗ Quốc Khánh',    '2023-10-05', 'ACTIVE');

-- 8. Công nợ & lịch sử thu phí
INSERT INTO payments (apartment_id, campaign_id, amount_due, amount_paid, status, payment_date, payer_name, collected_by, note) VALUES
-- Đợt 1: Phí dịch vụ T12/2026 (6.000đ/m2)
(1, 1, 270000.00,  270000.00,  'DA_NOP',       '2026-12-03 09:15:00', 'Hoàng Văn Đức',    3,    'Thanh toán chuyển khoản'),
(2, 1, 453000.00,  453000.00,  'DA_NOP',       '2026-12-04 14:20:00', 'Phạm Thu Hà',      3,    'Thanh toán tiền mặt'),
(3, 1, 540000.00,  300000.00,  'NOP_MOT_PHAN', '2026-12-05 10:00:00', 'Trần Văn Nam',     3,    '[05/12/2026 - Trần Văn Nam nộp 300.000đ]'),
(4, 1, 492000.00,  0.00,       'CHUA_NOP',     NULL,                  NULL,               NULL, NULL),
(6, 1, 960000.00,  960000.00,  'DA_NOP',       '2026-12-02 16:45:00', 'Đỗ Quốc Khánh',    3,    'Thanh toán chuyển khoản'),
-- Đợt 2: Phí quản lý T12/2026 (7.000đ/m2)
(1, 2, 315000.00,  315000.00,  'DA_NOP',       '2026-12-03 09:16:00', 'Hoàng Văn Đức',    3,    'Nộp cùng phí dịch vụ'),
(2, 2, 528500.00,  528500.00,  'DA_NOP',       '2026-12-04 14:21:00', 'Phạm Thu Hà',      3,    'Nộp tiền mặt'),
(3, 2, 630000.00,  0.00,       'CHUA_NOP',     NULL,                  NULL,               NULL, NULL),
(4, 2, 574000.00,  0.00,       'CHUA_NOP',     NULL,                  NULL,               NULL, NULL),
(6, 2, 1120000.00, 1120000.00, 'DA_NOP',       '2026-12-02 16:46:00', 'Đỗ Quốc Khánh',    3,    'Thanh toán chuyển khoản'),
-- Đợt 3: Quỹ vì người nghèo 2026 (Tự nguyện)
(1, 3, 0.00,       100000.00,  'DA_NOP',       '2026-11-25 10:30:00', 'Hoàng Văn Đức',    2,    'Ủng hộ quỹ tự nguyện'),
(2, 3, 0.00,       200000.00,  'DA_NOP',       '2026-11-28 15:10:00', 'Nguyễn Minh Quân', 2,    'Ủng hộ quỹ tự nguyện'),
(6, 3, 0.00,       500000.00,  'DA_NOP',       '2026-12-01 08:50:00', 'Đỗ Quốc Khánh',    2,    'Ủng hộ quỹ tự nguyện'),
-- Đợt 4: Quỹ vì biển đảo VN 2026 (Tự nguyện)
(2, 4, 0.00,       100000.00,  'DA_NOP',       '2026-11-28 15:12:00', 'Nguyễn Minh Quân', 2,    'Ủng hộ quỹ biển đảo'),
(3, 4, 0.00,       150000.00,  'DA_NOP',       '2026-12-02 11:00:00', 'Nguyễn Thị Mai',   2,    'Ủng hộ quỹ biển đảo'),
(6, 4, 0.00,       300000.00,  'DA_NOP',       '2026-12-01 08:52:00', 'Đỗ Quốc Khánh',    2,    'Ủng hộ quỹ biển đảo'),
-- Đợt 5: Phí gửi xe máy T12/2026 (70.000đ/xe ACTIVE)
(1, 5, 70000.00,   70000.00,   'DA_NOP',       '2026-12-03 09:17:00', 'Hoàng Văn Đức',    3,    '1 xe máy'),
(2, 5, 140000.00,  140000.00,  'DA_NOP',       '2026-12-04 14:22:00', 'Phạm Thu Hà',      3,    '2 xe máy'),
(3, 5, 70000.00,   0.00,       'CHUA_NOP',     NULL,                  NULL,               NULL, '1 xe máy'),
(4, 5, 70000.00,   0.00,       'CHUA_NOP',     NULL,                  NULL,               NULL, '1 xe máy (xe 29D1-999.00 đã INACTIVE)'),
(6, 5, 70000.00,   70000.00,   'DA_NOP',       '2026-12-02 16:47:00', 'Đỗ Quốc Khánh',    3,    '1 xe máy'),
-- Đợt 6: Phí gửi ô tô T12/2026 (1.200.000đ/xe ACTIVE)
(3, 6, 1200000.00, 0.00,       'CHUA_NOP',     NULL,                  NULL,               NULL, '1 ô tô'),
(6, 6, 1200000.00, 1200000.00, 'DA_NOP',       '2026-12-02 16:48:00', 'Đỗ Quốc Khánh',    3,    '1 ô tô');

-- 9. Hóa đơn thu hộ Điện, Nước, Internet (v2.0)
INSERT INTO utility_bills (apartment_id, utility_type, billing_month, billing_year, amount, status, payment_date) VALUES
(1, 'DIEN',     12, 2026, 650000.00,  'DA_NOP',   '2026-12-05 09:00:00'),
(1, 'NUOC',     12, 2026, 120000.00,  'DA_NOP',   '2026-12-05 09:00:00'),
(1, 'INTERNET', 12, 2026, 220000.00,  'DA_NOP',   '2026-12-05 09:00:00'),
(2, 'DIEN',     12, 2026, 980000.00,  'DA_NOP',   '2026-12-06 18:30:00'),
(2, 'NUOC',     12, 2026, 185000.00,  'DA_NOP',   '2026-12-06 18:30:00'),
(2, 'INTERNET', 12, 2026, 250000.00,  'CHUA_NOP', NULL),
(3, 'DIEN',     12, 2026, 1250000.00, 'CHUA_NOP', NULL),
(3, 'NUOC',     12, 2026, 210000.00,  'CHUA_NOP', NULL),
(3, 'INTERNET', 12, 2026, 250000.00,  'DA_NOP',   '2026-12-04 11:15:00'),
(4, 'DIEN',     12, 2026, 720000.00,  'CHUA_NOP', NULL),
(4, 'NUOC',     12, 2026, 140000.00,  'CHUA_NOP', NULL),
(6, 'DIEN',     12, 2026, 2450000.00, 'DA_NOP',   '2026-12-03 10:20:00'),
(6, 'NUOC',     12, 2026, 320000.00,  'DA_NOP',   '2026-12-03 10:20:00'),
(6, 'INTERNET', 12, 2026, 350000.00,  'DA_NOP',   '2026-12-03 10:20:00');

-- Kiểm tra nhanh tài khoản đã nạp
SELECT username, role, is_active FROM users;
