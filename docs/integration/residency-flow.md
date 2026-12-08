# BE1 luồng 2 | Hợp đồng tích hợp

Các quy tắc tạm vắng tiếp tục theo D3. Quyền tạo/sửa căn và hồ sơ, quyền đọc CCCD, tiếp nhận, chuyển căn, chuyển đi và khai tử là phương án do BE1 chọn để trình leader review trong PR #11. [D3](https://github.com/NguyenNguen/IT3180-BlueMoon/pull/4) · [PR #11](https://github.com/NguyenNguen/IT3180-BlueMoon/pull/11)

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

DB mới chạy `database/schema.sql`, `database/migrations/001_residency_absences.sql`, rồi `database/migrations/002_residency_memberships.sql`. DB đã có 001 chạy tiếp 002 một lần trên DB đích trước khi triển khai backend. Phối hợp leader về sao lưu và thời điểm chạy trên DB dùng chung.

002 giữ nguyên các cột nghiệp vụ cũ và sao chép các khoảng có căn cùng ngày bắt đầu/kết thúc nhất quán từ hồ sơ sang `residency_memberships`. Với hồ sơ đang cư trú, ngày kết thúc bỏ trống. Log cũ giữ nguyên ngày, lý do và `endDate`. Những log không có căn hoặc cán bộ xác minh được trả `null` ở chi tiết lịch sử cư dân. Lịch sử theo căn chỉ hiện sự kiện có căn nguồn hoặc căn đích đã ghi nhận. `legacyAbsence=true` đánh dấu log tạm vắng cũ chưa được liên kết với một đợt vắng có xác minh.

Khi dữ liệu cũ thiếu ngày thuộc căn hoặc nguồn căn của tạm vắng làm kết quả hiện diện không xác định được, BE3 nhận xung đột và cần đối soát trước. Đối chiếu `residents`, `residency_logs`, `residency_absences` và hồ sơ quản lý để xác minh căn tại thời điểm biến động, ngày đi/về thực tế và thông tin người ghi nhận nếu có. Sau khi có căn cứ, bổ sung khoảng hoặc liên kết đã xác minh trong đợt chỉnh dữ liệu có kiểm soát. `end_date` của log cũ tự nó chưa xác nhận ngày về thực tế.

## Chạy kiểm thử

Dùng MySQL 8.4 riêng trên loopback và JDK biên dịch được release 21. Tạo hai DB test có tên `bluemoonbe1test` + 12 ký tự hex thường, và cùng tên thêm hậu tố `fresh`. Nạp schema vào cả hai, nạp `seed_data.sql` vào DB thứ nhất, rồi chạy 001 và 002 vào cả hai. Khi nạp tệp, thay tên `bluemoon_db` ở `CREATE DATABASE` và `USE` bằng tên DB test tương ứng. DB fresh giữ trống để kiểm tra bootstrap. Dùng cổng của tiến trình MySQL test biệt lập.

Đặt `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` theo DB fixture. Đặt `BE1_ACCOUNT_TEST_DB`, `BE1_RESIDENCE_TEST_DB`, `BE1_EVENT_TEST_DB` cùng tên DB fixture. Đặt `BE1_FRESH_TEST_DB`, `BE1_FRESH_TEST_URL` theo DB fresh. Tài khoản fixture cần SELECT và quyền ghi/xóa dữ liệu thử trên `users`, `apartments`, `residents`, `residency_logs`, `residency_absences`, `residency_memberships`. Cấp `TRIGGER` trên bảng membership trong DB test để mô phỏng lỗi lúc chèn đợt ở căn đích. Tài khoản fresh cần SELECT và INSERT vào `users`.

Để chạy cả luồng 3 và 4, đặt thêm `BLUEMOON_FLOW_TEST_DB` bằng tên DB fixture. Tài khoản DB test cần quyền INSERT/UPDATE/DELETE trên `fee_types`, `fee_campaigns`, `payments` và `vehicles` để tạo, kiểm tra và dọn fixture.

Chạy từ thư mục `backend`.

~~~powershell
.\mvnw.cmd --batch-mode --no-transfer-progress clean '-Dtest=ResidencyLifecycleHttpTests,ResidencyHttpTests,ResidencyEventTests,ApartmentResidentTests' test
.\mvnw.cmd --batch-mode --no-transfer-progress '-Dtest=Flows234HttpTests,FeeManagementFlowTests,PaymentFlowTests' test
.\mvnw.cmd --batch-mode --no-transfer-progress clean test
~~~

`ResidencyLifecycleHttpTests` đăng ký và duyệt tài khoản, lấy JWT qua đăng nhập thật, tạo căn và hồ sơ từ HTTP, kiểm tra vai trò, khóa tài khoản, biến động, hiện diện, đồng thời và rollback. FE do thành viên phụ trách giao diện tích hợp từ các route trên.

`Flows234HttpTests` dùng JWT theo từng vai trò để kiểm tra từ căn hộ và cư trú đến sinh công nợ, ghi thanh toán và đọc số liệu. Bộ test xác nhận công nợ vẫn gắn với căn đã lập khi cư dân chuyển căn, khoản nộp vượt số dư bị từ chối và các khoản đóng góp gửi đồng thời được lưu đủ.
