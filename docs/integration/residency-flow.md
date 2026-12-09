# BE1 luồng 2 | Hợp đồng tích hợp

Quy tắc tạm vắng và quay về theo D3. Quyền tạo/sửa căn và hồ sơ, quyền đọc CCCD, tiếp nhận, chuyển căn, chuyển đi và khai tử theo phương án BE1 đã merge vào `develop` qua PR #11. PR ghi nhận nguồn quyết định là phương án BE1. D4 về căn đủ điều kiện thu theo kỳ vẫn chờ nhóm thu phí chốt. [D3](https://github.com/NguyenNguen/IT3180-BlueMoon/pull/4) · [PR #11](https://github.com/NguyenNguen/IT3180-BlueMoon/pull/11)

## API theo màn hình

Gửi `Authorization: Bearer <token>` từ `POST /api/auth/login`. Thiếu JWT hợp lệ hoặc tài khoản bị khóa trả `401`. Tài khoản đang hoạt động nhưng thiếu vai trò trả `403`. ADMIN quản lý tài khoản luồng 1 và nhận `403` trên các route cư trú dưới đây.

| Vai trò | Màn hình và method/path | Dữ liệu vào | Kết quả và lỗi nghiệp vụ |
| --- | --- | --- | --- |
| ACCOUNTANT | Tìm căn để thu phí · `GET /api/apartments` | `apartmentCode`, `page`, `size` tùy chọn | `200` trang căn, mỗi phần tử đúng `id`, `apartmentCode`, `areaM2`. `400` tham số sai. |
| MANAGER | Danh sách/tìm căn · `GET /api/apartments` | Cùng bộ lọc | `200` trang căn đầy đủ như chi tiết. `400` tham số sai. |
| MANAGER | Tạo căn · `POST /api/apartments` | `apartmentCode`, `floor`, `areaM2`, tùy chọn `apartmentType`, `status`, `ownerName`, `ownerPhone` | `201` căn đầy đủ. `400` dữ liệu sai, `409` mã trùng. |
| MANAGER | Chi tiết/sửa căn · `GET/PATCH /api/apartments/{id}` | PATCH gửi các trường căn cần sửa | `200` căn đầy đủ gồm `id` và các trường trên. `400` dữ liệu sai, `404` thiếu căn, `409` mã trùng. |
| MANAGER | Tiếp nhận hồ sơ mới · `POST /api/residents` | Header `Idempotency-Key` là UUID. JSON có `apartmentId`, `fullName`, `startDate`, tùy chọn `residencyStatus`, `dateOfBirth`, `gender`, `phone`, `cccd`, `relationshipToOwner`, `reason` | `201` hồ sơ cơ bản. `400` dữ liệu/header sai, `404` thiếu căn, `409` CCCD hoặc khóa tiếp nhận trùng. |
| MANAGER | Danh sách theo căn · `GET /api/residents?apartmentId={id}` | `apartmentId` bắt buộc, `page`, `size` tùy chọn | `200` trang hồ sơ cơ bản đang được ghi nhận thuộc căn, gồm cả người tạm vắng. `400` tham số sai, `404` thiếu căn. |
| MANAGER | Hồ sơ cơ bản cũ · `GET/PATCH /api/residents/{id}` | PATCH sửa `fullName`, `dateOfBirth` | `200` đúng bốn trường `id`, `apartmentId`, `fullName`, `dateOfBirth`. `400` dữ liệu sai hoặc gửi CCCD khác null, `404` thiếu hồ sơ. |
| MANAGER | Chi tiết nghiệp vụ · `GET /api/residents/{id}/details` | ID hồ sơ | `200` bốn trường cơ bản cùng `cccd` đầy đủ, `gender`, `phone`, `relationshipToOwner`, `residencyStatus`, `moveInDate`, `moveOutDate`. `400` ID sai, `404` thiếu hồ sơ. |
| MANAGER | Sửa hồ sơ nghiệp vụ · `PATCH /api/residents/{id}/details` | Chọn các trường `fullName`, `dateOfBirth`, `cccd`, `gender`, `phone`, `relationshipToOwner` | `200` hồ sơ cơ bản. `400` dữ liệu/trường sai, `404` thiếu hồ sơ, `409` CCCD trùng. |
| MANAGER | Ghi biến động · `POST /api/residents/{id}/residency-events` | `changeType`, `startDate`, tùy chọn `reason`, `expectedReturnDate` hoặc `apartmentId` theo loại | `201` sự kiện. `400` ngày/loại/tham số sai, `404` thiếu căn hoặc hồ sơ, `409` biến động trùng, sai thứ tự, xung đột trạng thái hoặc dữ liệu cũ cần đối soát. |
| MANAGER | Xem lịch sử cư dân/căn · `GET /api/residents/{id}/residency-events`, `GET /api/apartments/{id}/residency-events` | `page`, `size` tùy chọn | `200` trang sự kiện. `400` tham số sai, `404` thiếu hồ sơ/căn. |

`HEAD /api/apartments` áp dụng cùng quyền và bộ lọc như GET, với body rỗng. Xem [khởi tạo tài khoản và JWT](account-flow.md) để chạy nghiệp vụ trên DB mới.

Trang giữ định dạng `{ "items": [], "page": 0, "size": 20, "totalElements": 0 }`. `page` bắt đầu từ 0, `size` từ 1 đến 100, mặc định 20. Căn và hồ sơ xếp theo ID tăng dần. Lịch sử xếp theo `createdAt` rồi ID giảm dần. Bộ lọc `apartmentCode` so khớp toàn mã theo collation MySQL và trả trang rỗng nếu không khớp.

Căn nhận tầng 1–30 và diện tích dương với tối đa 6 chữ số phần nguyên, 2 chữ số phần thập phân. `apartmentType` là `KIOT`, `RESIDENTIAL` hoặc `PENTHOUSE`, mặc định `RESIDENTIAL`. `status` là `OCCUPIED` hoặc `VACANT`, mặc định `OCCUPIED`. Biến động cư trú giữ nguyên trạng thái căn. PATCH bỏ qua giá trị null hoặc trường vắng mặt. Dùng chuỗi rỗng để xóa chủ căn, điện thoại chủ căn hoặc các trường tùy chọn `cccd`, `gender`, `phone`, `relationshipToOwner` ở PATCH chi tiết. Giới tính nhận `NAM`, `NU`, `KHAC`. CCCD chưa khai được lưu null. MySQL giữ tính duy nhất cho CCCD đã khai và mã căn.

Khi tiếp nhận hoặc sửa hồ sơ, ngày sinh phải từ ngày bắt đầu cư trú đầu tiên đã ghi nhận trở về trước. Quy tắc vẫn dùng mốc đầu tiên sau khi cư dân chuyển căn hoặc được tiếp nhận lại. Nếu hồ sơ cũ thiếu mốc, hệ thống giữ nguyên dữ liệu và áp dụng quy tắc này khi đã có ngày bắt đầu.

### Ví dụ cho FE

Tạo căn qua `POST /api/apartments`.

~~~json
{"apartmentCode":"A1002","floor":10,"areaM2":70.50,"apartmentType":"RESIDENTIAL","status":"OCCUPIED","ownerName":"Chủ căn mẫu","ownerPhone":"0900000001"}
~~~

Tiếp nhận qua `POST /api/residents` với `Idempotency-Key: 5eff3e78-22d9-4b07-bbdd-970682ec7d85`. Khi gửi lại cùng yêu cầu sau lỗi mạng, giữ nguyên UUID. Nếu nhận `409`, kiểm tra danh sách/hồ sơ trước khi thao tác tiếp. Mỗi lần tiếp nhận người mới dùng một UUID mới. Với người từng chuyển đi, gửi sự kiện tiếp nhận trên ID cũ.

~~~json
{"apartmentId":42,"fullName":"Cư dân mẫu","dateOfBirth":"2000-01-02","relationshipToOwner":"Con","residencyStatus":"TAM_TRU","startDate":"2026-11-02"}
~~~

Đọc CCCD qua `GET /api/residents/{id}/details`. Đổi CCCD qua `PATCH /api/residents/{id}/details`, ví dụ `{"cccd":"000000000021"}`. Cả danh sách, phản hồi ghi hồ sơ và lịch sử đều loại trường CCCD. Không gửi CCCD trong lý do biến động.

Ghi biến động qua `POST /api/residents/{id}/residency-events`.

~~~json
{"changeType":"CHUYEN_CAN","apartmentId":43,"startDate":"2026-11-15","reason":"Đổi căn"}
~~~

Sự kiện trả `id`, `residentId`, `changeType`, `startDate`, `endDate`, `reason`, `createdAt`, `apartmentId`, `destinationApartmentId` và `recordedBy` (ID tài khoản lấy theo principal). Tạm vắng kèm `expectedReturnDate` nếu nhập, `endDate` khi khép đợt và `absenceEndType` cho biết nguyên nhân khép. Chuyển căn dùng chung một ID sự kiện ở lịch sử căn nguồn và căn đích.

## Biến động và ngày hiệu lực

- Hồ sơ mới mặc định `THUONG_TRU` và sinh một sự kiện `CHUYEN_DEN`. Chọn `TAM_TRU` để sinh một sự kiện tạm trú. Tiếp nhận lại hồ sơ đã chuyển đi dùng sự kiện `CHUYEN_DEN` hoặc `TAM_TRU` kèm `apartmentId` và ngày sau ngày chuyển đi.
- `TAM_VANG` giữ căn và loại cư trú gốc. Chọn `expectedReturnDate` nếu biết ngày dự kiến. `QUAY_VE` dùng ngày về thật ở `startDate`. Hai sự kiện chỉ hợp lệ khi lần lượt chưa mở đợt vắng và đang có đợt vắng. Ngày dự kiến/về thật trước ngày đi trả `400`. Trường `endDate` trong request phải để trống.
- `CHUYEN_CAN` cần `apartmentId` tồn tại khác căn hiện tại. Nếu còn đợt vắng mở, xử lý quay về trước khi chuyển nội bộ. Lịch sử lưu căn nguồn và căn đích.
- `CHUYEN_DI` và `KHAI_TU` áp dụng cho người đang có đợt thuộc căn. Chuyển đi cập nhật `DA_CHUYEN_DI`. Khai tử cập nhật `DA_KHAI_TU` và khóa các biến động tiếp theo. Cả hai kết thúc đợt thuộc căn và đóng đợt vắng đang mở bằng chính sự kiện kết thúc. Hai trạng thái giữ tham chiếu căn cuối cùng trong chi tiết hồ sơ.
- Hệ thống nhận ngày theo thứ tự không giảm. Cùng ngày có thể đi rồi về, khi đó vắng 0 ngày, hoặc về rồi chuyển căn. Mỗi loại sự kiện cho một cư dân chỉ được ghi một lần mỗi ngày. Kết thúc đợt thuộc căn cần ngày sau ngày bắt đầu đợt. Yêu cầu nộp lại hoặc sai thứ tự trả `409`.
- Danh sách hồ sơ và chi tiết phản ánh trạng thái theo biến động đã ghi gần nhất trong chuỗi. BE3 dùng ngày cần hỏi qua service hiện diện, kể cả khi đã có biến động hiệu lực ở ngày sau.

## Hợp đồng BE2 và BE3

- `ApartmentService.getSummary(apartmentId)` trả `id`, `apartmentCode`, `areaM2` cho BE2.
- `ResidencyEventService.getPresence(apartmentId, date)` trả `apartmentId`, `date`, `members`, `present`, `absent`. Đợt thuộc căn hoặc tạm vắng được tính từ ngày bắt đầu đến trước ngày kết thúc. Chuyển từ A sang B ngày 15 thì ngày 14 thuộc A, ngày 15 thuộc B. Khai tử hoặc chuyển đi ngày 20 thì ngày 19 còn thuộc căn, ngày 20 đã rời tập thành viên. Ngày dự kiến về chỉ để tham khảo.

## Migration và dữ liệu cũ

### Cài mới

Chạy [`database/schema.sql`](../../database/schema.sql). Schema đã gồm toàn bộ DDL của 001 và 002. Để bootstrap, dùng DB trống theo [luồng 1](account-flow.md#bootstrap-quản-trị-viên-trên-db-phát-triển-mới). Để dùng dữ liệu mẫu, chạy thêm [`database/seed_data.sql`](../../database/seed_data.sql), file này nạp luôn các giai đoạn thuộc căn đã xác minh từ hồ sơ mẫu.

### Nâng cấp DB hiện hữu

Chuẩn bị và kiểm tra trên bản sao DB, sao lưu DB đích và tạm dừng ghi của ứng dụng trong cửa sổ nâng cấp. Chọn đúng DB khi mở MySQL CLI hoặc Workbench. Chạy [`residency_upgrade_state.sql`](../../database/migrations/residency_upgrade_state.sql) trước khi chạy DDL và sau từng bước.

| Trạng thái | Mốc schema trong repo | Thao tác theo thứ tự |
| --- | --- | --- |
| `BEFORE_001` | DDL gốc ở [mốc #11](https://github.com/NguyenNguen/IT3180-BlueMoon/blob/79801d1/database/schema.sql). Các thay đổi cư trú lúc đó nằm trong migration riêng | Chạy [001](../../database/migrations/001_residency_absences.sql), kiểm tra `AFTER_001`, rồi theo hàng tiếp theo. |
| `AFTER_001` | Đã có `QUAY_VE`, index lịch sử và bảng `residency_absences` ba cột | Chạy [002](../../database/migrations/002_residency_memberships.sql), kiểm tra `SCHEMA_COMPLETE`. 002 hiện chỉ chứa DDL. |
| `SCHEMA_COMPLETE` | Schema từ [`bed5798`](https://github.com/NguyenNguen/IT3180-BlueMoon/commit/bed5798) hoặc DB đã chạy 002 lịch sử | Chạy [003](../../database/migrations/003_residency_membership_backfill.sql) để bổ sung giai đoạn thuộc căn còn thiếu. 001/002 đã hoàn tất theo cấu trúc. |
| `UNSUPPORTED_OR_INCOMPLETE` | Schema khác hoặc có dấu hiệu DDL dở dang | Dừng và đối chiếu các cột, index, khóa ngoại so với mốc repo trên bản sao. DDL MySQL commit theo từng câu lệnh, nên kiểm tra lại trạng thái sau lỗi trước khi chọn bước tiếp theo. |

003 giữ các giai đoạn đã có và chỉ thêm một giai đoạn cho hồ sơ chưa có lịch sử thuộc căn. Căn, ngày bắt đầu, trạng thái, ngày kết thúc nếu có và lịch sử biến động phải nhất quán. Giai đoạn mở giữ ngày kết thúc `NULL`. Khóa duy nhất trong MySQL giới hạn một giai đoạn mở trên mỗi cư dân. 003 báo `memberships_inserted`. Chạy lại trên cùng dữ liệu hợp lệ cho kết quả 0. Trước khi bật lại ứng dụng, chạy [`residency_reconciliation.sql`](../../database/migrations/residency_reconciliation.sql) để liệt kê ID hồ sơ thiếu căn cứ và ID log thiếu căn nguồn, cán bộ hoặc liên kết tạm vắng.

Giữ nguyên ngày, lý do và `endDate` trong log cũ. Lịch sử cư dân trả `null` cho căn hoặc cán bộ chưa xác minh. Lịch sử theo căn hiển thị log có căn nguồn hoặc đích đã ghi nhận. `legacyAbsence=true` đánh dấu log tạm vắng chưa có liên kết xác minh. Ngày dự kiến và `end_date` cũ chỉ là dữ liệu tham khảo để đối soát. Ngày về thực tế lấy từ sự kiện quay về được liên kết. Nếu còn thiếu dữ liệu để tính hiện diện, BE3 nhận `409`. Đối chiếu với hồ sơ quản lý trước khi bổ sung căn, khoảng cư trú hoặc liên kết còn thiếu.

## Chạy kiểm thử

Dùng MySQL 8.4 riêng trên loopback và JDK biên dịch được `release 21`. Tạo tên gốc `bluemoonbe1test` + 12 ký tự hex thường. Khi nạp bản sao các file SQL, thay định danh `bluemoon_db` ở `CREATE DATABASE` và `USE` bằng tên test. Cấp `JWT_SECRET` và `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` riêng cho test. Dùng các biến dưới đây để kích hoạt từng lớp.

| DB test | Chuẩn bị trước khi chạy | Biến và lớp kiểm thử |
| --- | --- | --- |
| Tên gốc | Nạp schema và seed hiện hành. Cấp SELECT, INSERT, UPDATE, DELETE. Cấp `TRIGGER` trên membership để mô phỏng lỗi khi chuyển căn | `SPRING_DATASOURCE_URL` trỏ DB này. `BE1_ACCOUNT_TEST_DB` và `BE1_RESIDENCE_TEST_DB` bằng tên DB. Chạy `AccountAccessTests`, `AccountFlowTests`, `ApartmentResidentTests`, `ResidencyEventTests`, `ResidencyHttpTests`, `ResidencyLifecycleHttpTests`. |
| Tên gốc + `fresh` | Chỉ nạp schema hiện hành. Cấp SELECT, INSERT, UPDATE | `BE1_FRESH_TEST_DB` và `BE1_FRESH_TEST_URL`. `FreshDatabaseIntegrationTests` bootstrap ADMIN, sau đó đăng ký, duyệt, tạo căn, tiếp nhận và chuyển căn bằng HTTP. |
| Tên gốc + `seed` | Nạp schema và seed hiện hành. Cấp SELECT, INSERT, UPDATE | `BE1_SEEDED_TEST_DB` và `BE1_SEEDED_TEST_URL`. `SeededResidencyHttpTests` chạy ngay trên DB vừa nạp seed và lấy giai đoạn thuộc căn từ seed. |
| Tên gốc + `upgrade` | Nạp schema và seed lịch sử ở `79801d1` bằng hai lệnh `git show 79801d1:database/schema.sql` và `git show 79801d1:database/seed_data.sql`. Cấp quyền DDL và DML trong DB test này | `BE1_UPGRADE_TEST_DB` và `BE1_UPGRADE_TEST_URL`. `ResidencyUpgradeTests` bắt đầu ở `BEFORE_001`, kiểm tra `AFTER_001`, rồi chạy 002/003 và chạy lại 003. |

Ba DB có hậu tố dùng chung tên người dùng và mật khẩu từ `SPRING_DATASOURCE_USERNAME` và `SPRING_DATASOURCE_PASSWORD`. Dựng lại các DB từ đúng mốc trước mỗi lần nghiệm thu. Đặt `BLUEMOON_FLOW_TEST_DB` bằng tên gốc để bật `FeeManagementFlowTests`, `Flows234HttpTests`, `PaymentFlowTests`, `VehicleFlowTests`, `UtilityBillFlowTests`, `UtilityBillConcurrencyHttpTests` và `StatisticFlowTests`.

Chạy toàn bộ suite từ thư mục `backend`. Đối chiếu `tests`, `failures`, `errors` và `skipped` của từng lớp trong `target/surefire-reports/TEST-*.xml` để xác minh các nhóm có biến kích hoạt đã chạy. [Lệnh dựng MySQL biệt lập và chạy tự động](../../README.md#5-hợp-đồng-và-kiểm-thử-backend)

~~~powershell
.\mvnw.cmd --batch-mode --no-transfer-progress clean test
~~~

`Flows234HttpTests` dùng cùng DB fixture với `BLUEMOON_FLOW_TEST_DB`. Lớp này kiểm tra công nợ giữ căn gốc sau khi chuyển căn, chặn nộp vượt số dư và bảo toàn đóng góp đồng thời.
