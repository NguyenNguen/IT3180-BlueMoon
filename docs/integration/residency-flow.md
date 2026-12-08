# BE1 luồng 2 | Hợp đồng tích hợp

Phân quyền theo [D2](https://github.com/NguyenNguen/IT3180-BlueMoon/pull/5) và quy tắc tạm vắng theo [D3](https://github.com/NguyenNguen/IT3180-BlueMoon/pull/4). Các API nhận Bearer JWT. Ca kiểm thử liên luồng đăng ký, duyệt, đăng nhập và khóa qua API thật. JWT từ phản hồi đăng nhập đi qua filter xác thực và kiểm tra vai trò của API cư trú.

| Bên dùng | API hoặc service | Vai trò HTTP | Dữ liệu |
| --- | --- | --- | --- |
| FE | GET /api/apartments | ACCOUNTANT | Mỗi căn gồm đúng id, apartmentCode, areaM2. |
| FE | GET /api/residents?apartmentId={id}, GET /api/residents/{id} | MANAGER | Mỗi hồ sơ có id, apartmentId, fullName, dateOfBirth. |
| FE | PATCH /api/residents/{id} | MANAGER | Sửa fullName và dateOfBirth, trả cùng DTO hồ sơ. |
| FE | POST /api/residents/{id}/residency-events | MANAGER | Trả 201 với log gồm id, residentId, changeType, startDate, endDate, reason, createdAt và expectedReturnDate nếu khai báo. |
| BE2, BE3 | ApartmentService.getSummary(apartmentId) | Service nội bộ | Cùng projection ba trường của kế toán. Diện tích hiện tại tính bằng m². |
| BE3 | ResidencyEventService.getPresence(apartmentId, date) | Service nội bộ | apartmentId, date, members, present, absent. |

Các danh sách dùng page từ 0, size mặc định 20 và tối đa 100, xếp id tăng dần. Response trang gồm items, page, size, totalElements. Thêm apartmentCode để lọc khớp toàn mã theo collation MySQL. Mã không khớp trả trang rỗng. Ví dụ căn fixture trả {"id":42,"apartmentCode":"1002","areaM2":70.50}. Với hồ sơ cư dân, id căn hoặc id cư dân chưa có trả 404. PATCH bỏ qua fullName và dateOfBirth khi giá trị vắng hoặc null. Gửi CCCD khác null qua PATCH trả 400. CCCD, số điện thoại, quan hệ chủ hộ và trạng thái cư trú nằm ngoài DTO đọc. Các route đã duyệt trả 401 khi thiếu hoặc sai xác thực và 403 khi tài khoản đang hoạt động thiếu vai trò.

## Biến động cư trú

- Tạm vắng nhận changeType=TAM_VANG, startDate là ngày đi, expectedReturnDate tùy chọn và reason tùy chọn.
- Quay về nhận changeType=QUAY_VE, startDate là ngày thực tế về và reason tùy chọn. Ngày thực tế được lưu trong log quay về. Ngày này xuất hiện ở endDate của đợt vắng khi đọc lịch sử nội bộ.
- Ngày dự kiến hoặc ngày thực tế trước ngày đi, endDate trong request, và loại chưa hỗ trợ trả 400. Quay về khi chưa có đợt mở hoặc tạo đợt chồng lấn trả 409.
- Khi ghi biến động, service khóa hàng cư dân, ghi log và cập nhật đợt vắng cùng giao dịch. Liên kết căn và loại thường trú hoặc tạm trú được giữ nguyên. Ngày đi tính vắng, ngày về thực tế tính có mặt, và đợt đi về cùng ngày có số ngày vắng bằng 0.
- BE3 tính hồi tố khoảng vắng trong tập cư dân liên kết với căn hiện tại, loại bản ghi DA_CHUYEN_DI. Với căn 1002 có hai người, một người đi 10/11, dự kiến về 11/11 và thực tế về 15/11, kết quả theo thứ tự thuộc căn, có mặt, tạm vắng là (2, 2, 0) ngày 9/11, (2, 1, 1) ngày 10/11 và 12/11, (2, 2, 0) ngày 15/11.
- Tạo/sửa và xem chi tiết căn, tạo cư dân, thao tác CCCD qua HTTP, đọc toàn bộ lịch sử và kiêm nhiệm còn chờ D2. Service vẫn hỗ trợ tạo/sửa căn, tạo hồ sơ và đọc lịch sử nội bộ. Tạo hồ sơ có thể lưu quan hệ chủ hộ và loại cư trú ban đầu THUONG_TRU hoặc TAM_TRU. MySQL giữ ràng buộc duy nhất cho mã căn và CCCD khác null.
- Schema hiện có log TAM_TRU và CHUYEN_DI. Nghiệp vụ ghi mới hai loại này, chuyển căn, lịch sử liên kết căn, khai tử và người ghi nhận còn chờ quyết định. Khai tử cần thêm biểu diễn trạng thái và loại log. D4 về căn thuộc phạm vi thu theo kỳ vẫn do nhóm chốt.

## Migration và dữ liệu cũ

Với một DB chưa có thay đổi cư trú, áp dụng database/migrations/001_residency_absences.sql một lần trên schema đã nạp trước khi bật các API ghi biến động và service thống kê hiện diện. Migration thêm QUAY_VE vào enum của residency_logs.change_type, chỉ mục lịch sử và bảng residency_absences có khóa ngoại tới log đi/về. Đồng bộ với Leader khi triển khai trên DB dùng chung.

Các log TAM_VANG cũ giữ nguyên end_date. Lịch sử nội bộ có legacyAbsence=true cho log cũ chưa liên kết. BE3 cần đối soát ngày thực tế quay về và loại cư trú của bản ghi legacy trước khi tổng hợp. Service báo xung đột khi dữ liệu chưa đối soát ảnh hưởng kết quả.

## Chạy kiểm thử

Dùng MySQL 8.4 riêng trên loopback và JDK hỗ trợ biên dịch release 21. Tạo database mang tên bluemoonbe1test theo sau bởi 12 ký tự hex thường, nạp schema và seed vào database đó rồi chạy migration 001. Đặt SPRING_DATASOURCE_URL, SPRING_DATASOURCE_USERNAME, SPRING_DATASOURCE_PASSWORD cho DB test. Đặt BE1_RESIDENCE_TEST_DB và BE1_EVENT_TEST_DB cùng tên database fixture. Tài khoản test cần SELECT trên DB, INSERT/UPDATE trên apartments, residents, residency_logs, residency_absences, INSERT/UPDATE/DELETE trên users, và DELETE trên apartments, residency_absences để dọn fixture TCP. Các ca kiểm tra database đang kết nối trước khi ghi fixture.

Để chạy cả test tài khoản trong full suite, đặt BE1_ACCOUNT_TEST_DB bằng tên database fixture. Tạo thêm DB cùng tên với hậu tố fresh, nạp schema và migration 001, giữ trống các bảng. Gán BE1_FRESH_TEST_DB và BE1_FRESH_TEST_URL lần lượt bằng tên và URL JDBC của DB này. Tài khoản test cần SELECT trên DB fresh và INSERT trên bảng users để kiểm tra bootstrap quản trị viên.

Chạy từ backend bằng Maven Wrapper:

~~~powershell
.\mvnw.cmd --batch-mode --no-transfer-progress clean '-Dtest=ResidencyHttpTests#loginTokenRespectsResidencyPermissionsAfterApprovalAndLock' test
.\mvnw.cmd --batch-mode --no-transfer-progress clean test
~~~
