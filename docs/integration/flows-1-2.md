# BlueMoon | Bàn giao tích hợp tài khoản và cư trú

Nhánh `feat/be1-contracts` lấy từ `origin/develop` tại `9b4c912`. Đích PR là `develop`, theo quy ước trong [README](../../README.md#5-quy-ước-làm-việc-git-của-nhóm). Nhánh được làm trong worktree riêng. Đây là PR đầu tiên của chuỗi Backend 1. Các PR tính năng tiếp theo lấy base sau khi PR tiền nhiệm đã vào `develop`. Nếu cần làm sớm, ghi rõ PR phụ thuộc và base tạm trong mô tả PR.

## 1. Yêu cầu và quyết định

- **Đề bài yêu cầu.** Theo phần mô tả được cung cấp của “Đề tài bài tập lớn”, trang in 7 yêu cầu đăng nhập bằng tài khoản đã cung cấp, quản lý thông tin cá nhân và đổi mật khẩu. Trang 8 liệt kê đăng ký tài khoản. Luồng 2 bao gồm căn hộ, nhân khẩu, biến động, tạm trú và tạm vắng. Trang 6 mô tả phí theo diện tích sở hữu. Việc xét căn đủ điều kiện thu phí và xác định có người ở cần hai quy tắc riêng. Xe và tiện ích thuộc v2.0. Bản đề gốc chưa có trong checkout để đối chiếu trực tiếp.
- **Nhóm đã duyệt.** Chưa có quyết định D1–D4 được ghi nhận trong repo hoặc tài liệu đầu vào. Mục 2 ghi những gì đang có trên `develop`. Quyền truy cập trong ma trận vẫn cần nhóm xác nhận.
- **Đang đề xuất.** Toàn bộ endpoint, chữ ký service/controller, payload HTTP và mô hình cấp quyền ở mục 3–5 dùng để review và mock. Các DTO Java hiện có thể kiểm thử độc lập.

| Quyết định | Đề xuất để review | Ai cần xác nhận và phần còn mở |
|---|---|---|
| D1. Đăng ký và cấp tài khoản | Người dùng gửi hồ sơ, backend lưu mật khẩu băm và tiếp nhận yêu cầu với 202. Tài khoản chưa đủ điều kiện đăng nhập cho đến khi người được nhóm giao quyền duyệt và cấp vai trò. Tài khoản quản trị đầu tiên cấp qua quy trình triển khai riêng. Đăng ký theo lời mời là phương án khác để nhóm xem xét. | BE1, BE2, BE3, FE chốt ai được gửi và duyệt, API duyệt, cách biểu diễn chờ duyệt/từ chối/khóa, cùng chính sách mật khẩu và hiệu lực JWT sau khi đổi. |
| D2. Quyền và dữ liệu được xem | Người đã xác thực thao tác trên hồ sơ của mình. Nhóm sẽ chỉ định quyền đọc/ghi căn hộ, hồ sơ cư dân và nhật ký riêng cho từng nghiệp vụ. | BE1, BE2, BE3, FE chốt ánh xạ vào role hiện có, đặc biệt role được phép đọc danh sách căn hộ và phạm vi dữ liệu cá nhân. |
| D3. Cư trú | Tách loại cư trú và đợt vắng mặt về mặt nghiệp vụ. Tạm vắng giữ liên kết căn. Quay về đóng đợt vắng. Chuyển đi kết thúc thời gian cư trú tại căn. | BE1, BE3, FE chốt chuyển căn, ngày hiệu lực, hồi tố, thời gian bắt đầu/kết thúc, xử lý quay về, điều kiện xung đột và trường thông tin bổ sung. Chốt có cần lưu người ghi nhận. |
| D4. Căn đang sử dụng và căn đủ điều kiện thu phí | Dùng `id`, `apartmentCode`, `areaM2` làm dữ liệu căn cơ bản. Xác định riêng trạng thái sử dụng, số người hiện diện và phạm vi thu của từng khoản theo kỳ. | BE1, BE2, BE3 chốt căn trống có thuộc kỳ thu cụ thể hay không, ngày hiệu lực và dữ liệu chụp tại kỳ. |

Nếu nhóm chọn chờ duyệt, phải ghi `is_active=false` một cách tường minh khi tiếp nhận vì schema mặc định `TRUE`. D1 cần chốt cách phân biệt hồ sơ chờ duyệt với tài khoản đã bị khóa. Sau khi chọn phương án, service mới quyết định về phiên hiện hành khi đổi mật khẩu và chuyển lỗi tài khoản bị vô hiệu hóa sang 401 theo `ErrorResponse`.

Khi duyệt từng mục, bổ sung lựa chọn, người xác nhận, ngày hiệu lực và link PR ngay trong hàng tương ứng.

## 2. Kiểm kê develop và phần sẽ tái sử dụng

| Thành phần | Bằng chứng và cách dùng |
|---|---|
| Stack và quy ước nhóm | [pom.xml](../../backend/pom.xml) khai báo Java 21, Spring Boot 4.2.0, MVC, Data JPA, Jakarta Validation, MySQL, Lombok và JJWT. [Maven Wrapper](../../backend/.mvn/wrapper/maven-wrapper.properties) dùng 3.10.2. README ghi Java 17+ và bảng phân công 5 vị trí, còn PR này theo Java 21 trong POM và phân vai 3 BE, 1 FE người dùng giao. Không tìm thấy `AGENTS.md` trong checkout và các thư mục tổ tiên đã kiểm tra. |
| Schema và migration | [schema.sql](../../database/schema.sql) và [seed_data.sql](../../database/seed_data.sql) là nền khởi tạo MySQL. [application.properties](../../backend/src/main/resources/application.properties) dùng `ddl-auto=none`. Base chưa có Flyway/Liquibase. Dùng bảng hiện có khi điều kiện nghiệp vụ phù hợp. |
| Route, lớp cha và đặc tả | [SecurityConfig](../../backend/src/main/java/com/bluemoon/config/SecurityConfig.java) có hai matcher placeholder `/api/auth/login` và `/api/auth/register` cho phép truy cập ẩn danh. Các path còn lại yêu cầu xác thực. Chưa có handler MVC cho hai path, controller/service nghiệp vụ, lớp cha controller/service hoặc OpenAPI. Repository đã kế thừa `JpaRepository<Entity, Long>`. |
| Xác thực và cấp tài khoản hiện hành | [Seed](../../database/seed_data.sql) nạp tài khoản mẫu vào `users`. Chưa có luồng ứng dụng để cấp hoặc duyệt tài khoản. [User](../../backend/src/main/java/com/bluemoon/entity/User.java) và [UserRepository](../../backend/src/main/java/com/bluemoon/repository/UserRepository.java) đã có hồ sơ và tra cứu username/email. Schema có `is_active` và role `ADMIN`, `MANAGER`, `ACCOUNTANT`. Quy trình duyệt vẫn cần mô hình trạng thái riêng theo D1. Tái sử dụng `AuthenticationManager` và BCrypt trong SecurityConfig, [CustomUserDetailsService](../../backend/src/main/java/com/bluemoon/config/CustomUserDetailsService.java), [JwtService](../../backend/src/main/java/com/bluemoon/config/JwtService.java) và [JwtAuthenticationFilter](../../backend/src/main/java/com/bluemoon/config/JwtAuthenticationFilter.java). Filter dùng username làm principal và kiểm tra tài khoản hoạt động. |
| Lỗi và validation | Dùng [ErrorResponse](../../backend/src/main/java/com/bluemoon/exception/ErrorResponse.java), [GlobalExceptionHandler](../../backend/src/main/java/com/bluemoon/exception/GlobalExceptionHandler.java) và [JwtAuthenticationEntryPoint](../../backend/src/main/java/com/bluemoon/config/JwtAuthenticationEntryPoint.java). MVC đã có xử lý JSON sai định dạng, `@Valid`, 400/401/403/404/409. Payload gồm `timestamp`, `status`, `error`, `message`, `path`, và `fieldErrors` khi có. Mock chuyển từ `code` của bản cũ sang các trường của `ErrorResponse`. Hợp đồng JSON 403 từ tầng filter cần kiểm tra riêng khi mở API vì SecurityConfig chỉ nối entry point 401. |
| Căn hộ và phân trang | [Apartment](../../backend/src/main/java/com/bluemoon/entity/Apartment.java) có `Long id`, `apartmentCode`, `floor`, `BigDecimal areaM2`. Schema yêu cầu mã, tầng và diện tích khi tạo. [ApartmentRepository](../../backend/src/main/java/com/bluemoon/repository/ApartmentRepository.java) có `findByApartmentCode`, `existsByApartmentCode` và kế thừa `findAll(Pageable)`. Repo chưa có chuẩn JSON cho trang. Mock cũ dùng `code`; mock này dùng `apartmentCode` cho cả JSON và tham số tìm kiếm. |
| Cư dân và biến động | [ResidentRepository](../../backend/src/main/java/com/bluemoon/repository/ResidentRepository.java) có `findByApartmentId` trả `List`. Triển khai phân trang thêm overload `findByApartmentId(Long, Pageable)` khi làm tính năng. [ResidencyLogRepository](../../backend/src/main/java/com/bluemoon/repository/ResidencyLogRepository.java) có `findByResidentIdOrderByCreatedAtDesc`. Giữ cách sắp theo thời điểm ghi và thêm id để ổn định khi phân trang. Schema gộp `TAM_VANG` vào `residents.residency_status` và log chưa có người ghi nhận, khác với mô hình ở D3. |
| Test và FE | [BackendApplicationTests](../../backend/src/test/java/com/bluemoon/BackendApplicationTests.java) chỉ có `contextLoads`, chạy cùng cấu hình datasource của ứng dụng. [axiosClient.js](../../frontend/src/api/axiosClient.js) có sẵn prefix `/api` và gửi Bearer. FE gọi path tương đối qua client này. |

## 3. Ma trận hợp đồng dự kiến

Tên controller và service dưới đây là chữ ký thiết kế. Tên trong hai cột Java mô tả thao tác, còn yêu cầu quyền nằm ở cột riêng. Trong chữ ký controller, `Principal` do Spring Security cấp, `Pageable` lấy từ query, các DTO request là `@Valid @RequestBody`. Biến `id`, `residentId`, `userId` lấy từ path. Controller trả `ResponseEntity<T>` theo kiểu và status trong bảng, dùng `ResponseEntity<Void>` cho 204. Service lấy `username` từ principal cho thao tác hồ sơ và nhật ký.

| Use case | HTTP | Request → response | Controller dự kiến | Service dự kiến | Quyền cần có | Lỗi dự kiến | Bên dùng |
|---|---|---|---|---|---|---|---|
| Đăng ký | `POST /api/auth/register` | `RegisterRequest` → 202 `RegistrationResponse` | `AuthController.register(RegisterRequest request)` | `RegistrationResponse AuthService.register(RegisterRequest request)` | Chủ thể được gửi hồ sơ theo D1. Matcher hiện cho truy cập ẩn danh. | 400 dữ liệu sai, 409 trùng username | FE |
| Duyệt đăng ký nếu chọn phương án chờ duyệt | `POST /api/admin/users/{userId}/approval` | `ApproveRegistrationRequest` → 204, DTO và vai trò hợp lệ chờ D1–D2 | `AccountAdminController.approveRegistration(Principal principal, Long userId, ApproveRegistrationRequest request)` | `void AccountAdminService.approveRegistration(String actorUsername, Long userId, ApproveRegistrationRequest request)` | Quyền duyệt và cấp vai trò theo D1–D2 | 400, 401, 403, 404, 409 trạng thái không cho duyệt | FE |
| Đăng nhập | `POST /api/auth/login` | `LoginRequest` → 200 `LoginResponse` | `AuthController.login(LoginRequest request)` | `LoginResponse AuthService.login(LoginRequest request)` | Cho gửi ẩn danh. Tài khoản hợp lệ và được kích hoạt mới nhận JWT. | 400, 401 sai thông tin hoặc tài khoản chưa đủ điều kiện | FE |
| Xem hồ sơ mình | `GET /api/auth/me` | — → 200 `ProfileResponse` | `ProfileController.getProfile(Principal principal)` | `ProfileResponse ProfileService.getProfile(String username)` | Chủ tài khoản đã xác thực, chờ xác nhận D2 | 401, 404 hồ sơ không còn tồn tại | FE |
| Sửa hồ sơ mình | `PATCH /api/auth/me` | `UpdateProfileRequest` → 200 `ProfileResponse` | `ProfileController.updateProfile(Principal principal, UpdateProfileRequest request)` | `ProfileResponse ProfileService.updateProfile(String username, UpdateProfileRequest request)` | Chủ tài khoản đã xác thực, chờ xác nhận D2 | 400, 401, 404, 409 email trùng | FE |
| Đổi mật khẩu | `POST /api/auth/me/change-password` | `ChangePasswordRequest` → 204 | `ProfileController.changePassword(Principal principal, ChangePasswordRequest request)` | `void ProfileService.changePassword(String username, ChangePasswordRequest request)` | Chủ tài khoản đã xác thực và xác minh mật khẩu hiện tại | 400, 401 mật khẩu hiện tại sai hoặc phiên không hợp lệ, 404 | FE |
| Liệt kê, tìm căn theo mã | `GET /api/apartments?apartmentCode=P1002&page=0&size=20` | Mã nếu có và phân trang → 200 `PageResponse<ApartmentResponse>` | `ApartmentController.listApartments(String apartmentCode, Pageable pageable)` | `PageResponse<ApartmentResponse> ApartmentService.listApartments(String apartmentCode, Pageable pageable)` | Quyền đọc danh sách căn theo D2 | 400 query sai, 401, 403 | FE, BE2, BE3 |
| Xem căn theo id | `GET /api/apartments/{id}` | id nội bộ → 200 `ApartmentResponse` | `ApartmentController.getApartment(Long id)` | `ApartmentResponse ApartmentService.getApartment(Long id)` | Quyền đọc chi tiết căn theo D2 | 400, 401, 403, 404 | FE |
| Tạo căn | `POST /api/apartments` | `ApartmentCreateRequest` → 201 `ApartmentResponse` | `ApartmentController.createApartment(ApartmentCreateRequest request)` | `ApartmentResponse ApartmentService.createApartment(ApartmentCreateRequest request)` | Quyền ghi căn theo D2 | 400, 401, 403, 409 mã căn trùng | FE |
| Sửa căn | `PATCH /api/apartments/{id}` | id + `ApartmentUpdateRequest` → 200 `ApartmentResponse` | `ApartmentController.updateApartment(Long id, ApartmentUpdateRequest request)` | `ApartmentResponse ApartmentService.updateApartment(Long id, ApartmentUpdateRequest request)` | Quyền ghi căn theo D2 | 400, 401, 403, 404, 409 mã căn trùng | FE |
| Tra cứu cư dân theo căn | `GET /api/residents?apartmentId=42&page=0&size=20` | id căn bắt buộc và phân trang → 200 `PageResponse<ResidentResponse>` | `ResidentController.listResidents(Long apartmentId, Pageable pageable)` | `PageResponse<ResidentResponse> ResidentService.listResidents(Long apartmentId, Pageable pageable)` | Quyền xem cư dân của căn theo D2 | 400, 401, 403, 404 căn chưa có | FE |
| Xem cư dân theo id | `GET /api/residents/{id}` | id cư dân → 200 `ResidentResponse` | `ResidentController.getResident(Long id)` | `ResidentResponse ResidentService.getResident(Long id)` | Quyền xem hồ sơ cư dân theo D2 | 400, 401, 403, 404 | FE |
| Tạo hồ sơ cư dân | `POST /api/residents` | `ResidentCreateRequest` → 201 `ResidentResponse` | `ResidentController.createResident(ResidentCreateRequest request)` | `ResidentResponse ResidentService.createResident(ResidentCreateRequest request)` | Quyền ghi hồ sơ cư dân theo D2 | 400, 401, 403, 404 căn chưa có | FE |
| Sửa hồ sơ cư dân | `PATCH /api/residents/{id}` | id + `ResidentUpdateRequest` → 200 `ResidentResponse` | `ResidentController.updateResident(Long id, ResidentUpdateRequest request)` | `ResidentResponse ResidentService.updateResident(Long id, ResidentUpdateRequest request)` | Quyền ghi hồ sơ cư dân theo D2 | 400, 401, 403, 404 | FE |
| Ghi biến động, gồm tạm trú và tạm vắng | `POST /api/residents/{residentId}/residency-events` | id cư dân + `ResidencyEventRequest` → 201 `ResidencyEventResponse` | `ResidencyEventController.recordEvent(Principal principal, Long residentId, ResidencyEventRequest request)` | `ResidencyEventResponse ResidencyEventService.recordEvent(String actorUsername, Long residentId, ResidencyEventRequest request)` | Quyền ghi biến động theo D2–D3 | 400 loại/ngày sai, 401, 403, 404, 409 nếu xung đột nghiệp vụ đã chốt | FE |
| Xem lịch sử biến động | `GET /api/residents/{residentId}/residency-events?page=0&size=20` | id cư dân + phân trang → 200 `PageResponse<ResidencyEventResponse>` | `ResidencyEventController.listEvents(Long residentId, Pageable pageable)` | `PageResponse<ResidencyEventResponse> ResidencyEventService.listEvents(Long residentId, Pageable pageable)` | Quyền đọc nhật ký theo D2 | 400, 401, 403, 404 cư dân chưa có | FE, BE3 review nhu cầu tổng hợp |

Chữ ký query đề xuất dùng `@RequestParam(required = false)` cho `apartmentCode` và `@RequestParam` bắt buộc cho `apartmentId`. Các id từ path/query là số nguyên dương. Đề xuất trang bắt đầu từ 0, mặc định 20, giới hạn 100, căn hộ và cư dân xếp `id ASC`, biến động xếp `createdAt DESC, id DESC`. Kiểm tra query trước khi chuyển sang `Pageable` nếu cần trả 400 cho chỉ số âm hoặc kích thước ngoài giới hạn. Bỏ query `apartmentCode` để liệt kê toàn bộ. Nếu có mã, tìm khớp chính xác. Mã không khớp trả trang rỗng, căn tồn tại nhưng chưa có cư dân cũng trả trang rỗng.

Lát cắt danh sách căn khi D2 được duyệt sẽ đi từ `ApartmentController.listApartments` qua `ApartmentService.listApartments` tới `ApartmentRepository.findAll(Pageable)` hoặc `findByApartmentCode` cho bộ lọc chính xác. Với bộ lọc mã duy nhất, tổng là 0 hoặc 1 theo kết quả tìm. Trang ngoài phạm vi có `items: []`. Service ánh xạ sang `ApartmentResponse`. Quy tắc xác thực mặc định là nền kỹ thuật. Quyền đọc căn hộ theo role vẫn chờ D2, vì vậy PR này chưa đăng ký handler.

## 4. DTO và mock JSON cho FE

Các DTO Java 21 nằm trong [com.bluemoon.dto](../../backend/src/main/java/com/bluemoon/dto). [Be1DtoTests](../../backend/src/test/java/com/bluemoon/dto/Be1DtoTests.java) dùng Jackson và Jakarta Validation để kiểm tra dữ liệu đi qua các DTO. Kiểm tra này chạy độc lập với MVC, security và database. PATCH đề xuất bỏ qua trường vắng mặt hoặc `null` và báo 400 với chuỗi chỉ có khoảng trắng. Cách xóa email, số điện thoại hoặc ngày sinh chờ nhóm chốt. DTO hồ sơ quản trị đi riêng theo D1–D2. Các trường liên hệ chủ hộ, CCCD, loại căn và trạng thái sử dụng/cư trú cần chốt mục đích xuất dữ liệu trước khi đưa vào hợp đồng. Ở PR tính năng, kiểm tra xử lý JSON thừa tại MVC trước khi chốt hành vi 400. DTO hồ sơ chỉ chứa `fullName`, `email` và `phone`. Thông tin đăng nhập, mã cư dân và liên hệ trong các ví dụ đều là giá trị mock.

### Tài khoản

`POST /api/auth/register` theo phương án chờ duyệt. Request rồi đến response 202.

~~~json
{"username":"staff-mock","password":"<mật-khẩu-do-người-dùng-nhập>","fullName":"Cán bộ mẫu"}
~~~

~~~json
{"username":"staff-mock"}
~~~

`POST /api/auth/login`. Request rồi đến response 200. FE chỉ dùng token thực từ API sau khi có PR tính năng.

~~~json
{"username":"staff-mock","password":"<mật-khẩu-do-người-dùng-nhập>"}
~~~

~~~json
{"token":"<jwt-mock>"}
~~~

`PATCH /api/auth/me` với request bên dưới. Cả GET và PATCH trả 200 với cấu trúc hồ sơ sau.

~~~json
{"fullName":"Cán bộ mẫu","email":"staff@example.invalid"}
~~~

~~~json
{"id":7,"username":"staff-mock","fullName":"Cán bộ mẫu","email":"staff@example.invalid","phone":null}
~~~

`POST /api/auth/me/change-password` trả 204 và body rỗng khi thành công.

~~~json
{"currentPassword":"<mật-khẩu-hiện-tại>","newPassword":"<mật-khẩu-mới>"}
~~~

### Căn hộ và cư dân

`POST /api/apartments` nhận payload sau và trả 201 với một phần tử theo cấu trúc `ApartmentResponse`. Ví dụ PATCH chỉ cần `{"areaM2":72.00}`.

~~~json
{"apartmentCode":"P1002","floor":10,"areaM2":70.50}
~~~

`GET /api/apartments?apartmentCode=P1002&page=0&size=20` trả 200.

~~~json
{"items":[{"id":42,"apartmentCode":"P1002","floor":10,"areaM2":70.50}],"page":0,"size":20,"totalElements":1}
~~~

`POST /api/residents` nhận payload sau. `apartmentId` là id nội bộ. Ví dụ PATCH chỉ cần `{"fullName":"Cư dân mẫu đã sửa"}`.

~~~json
{"apartmentId":42,"fullName":"Cư dân mẫu","dateOfBirth":"2000-04-18"}
~~~

Response 201 hoặc payload một mục trong `GET /api/residents?apartmentId=42`.

~~~json
{"id":73,"apartmentId":42,"fullName":"Cư dân mẫu","dateOfBirth":"2000-04-18"}
~~~

### Biến động

`POST /api/residents/73/residency-events` với ví dụ tạm vắng. Schema hiện lưu được các loại `TAM_TRU`, `TAM_VANG`, `CHUYEN_DEN`, `CHUYEN_DI`. DTO nhận loại và ngày bắt đầu, service tính năng sẽ xác nhận loại, thứ tự ngày, khoảng trùng và cách cập nhật trạng thái theo D3. Danh tính người thao tác đến từ principal. Cấu trúc response 201 cũng là một mục trong trang lịch sử.

~~~json
{"changeType":"TAM_VANG","startDate":"2026-12-07","endDate":"2026-12-10","reason":"Ví dụ tạm vắng"}
~~~

~~~json
{"id":114,"residentId":73,"changeType":"TAM_VANG","startDate":"2026-12-07","endDate":"2026-12-10","reason":"Ví dụ tạm vắng","createdAt":"2026-12-07T09:30:00"}
~~~

### Lỗi và dữ liệu rỗng

400 khi tạo cư dân thiếu `apartmentId`. Dùng `status` và `fieldErrors`. Nội dung lỗi có thể thay đổi theo locale.

~~~json
{"timestamp":"2026-12-07 09:30:00","status":400,"error":"Dữ liệu đầu vào không hợp lệ","message":"Vui lòng kiểm tra lại các trường thông tin bắt buộc.","path":"/api/residents","fieldErrors":{"apartmentId":"Bắt buộc nhập căn hộ."}}
~~~

401 khi phiên hết hạn, theo cấu trúc của entry point hiện có.

~~~json
{"timestamp":"2026-12-07 09:30:00","status":401,"error":"Chưa xác thực","message":"Phiên đăng nhập không hợp lệ hoặc đã hết hạn. Vui lòng đăng nhập lại.","path":"/api/auth/me"}
~~~

404 khi tạo cư dân với id căn chưa có.

~~~json
{"timestamp":"2026-12-07 09:30:00","status":404,"error":"Không tìm thấy dữ liệu","message":"Không tìm thấy căn hộ đã chọn.","path":"/api/residents"}
~~~

200 với trang rỗng khi mã căn không khớp.

~~~json
{"items":[],"page":0,"size":20,"totalElements":0}
~~~

## 5. Bàn giao giữa các nhóm

| Bên dùng | Dữ liệu và phần cần review |
|---|---|
| BE2 | Xác nhận id căn, mã hiển thị, diện tích m² và cách ghép dữ liệu theo kỳ. Đối chiếu D4 trước khi dùng tình trạng cư trú để xác định căn phải đóng phí. |
| BE3 | Xác nhận dữ liệu cần cho thu phí và số liệu tổng hợp. Chốt cách đếm người thuộc căn, người hiện diện và người tạm vắng. |
| FE | Dùng mock để làm biểu mẫu, xử lý loading/trang rỗng và lỗi theo HTTP status. Review tên field, phân trang, quy trình đăng ký và điều kiện hiển thị thao tác sau khi D1–D2 được duyệt. |

Các ca nghiệm thu của PR tính năng gồm đăng ký rồi xác thực đúng điều kiện, sửa hồ sơ đúng chủ thể, kiểm tra mật khẩu hiện tại, thêm cư dân và truy vấn theo id căn, ghi tạm trú/tạm vắng và tra lịch sử. Chốt với BE2 và BE3 kết quả mong đợi cho căn trống có diện tích 70,50 m² trước khi tích hợp phí và báo cáo.

| PR / nhánh | Đã chạy được | Việc còn mở | Lệnh kiểm tra thực chạy và kết quả |
|---|---|---|---|
| Khởi tạo bàn giao | Bản dự thảo luồng 1–2 | Đối chiếu repo | Chưa kiểm thử |
| `feat/be1-contracts` → `develop` | 16 DTO Java được biên dịch và dùng trong `Be1DtoTests`. Mock JSON dành cho FE. | D1–D4. Các lớp controller/service trong ma trận mới có chữ ký đề xuất. Chờ D2 trước khi mở GET danh sách căn. | `./mvnw.cmd --batch-mode --no-transfer-progress -Dtest=Be1DtoTests test` đạt 6/6. `./mvnw.cmd --batch-mode --no-transfer-progress test` đạt 6 test DTO và lỗi ở `BackendApplicationTests.contextLoads` vì MySQL tại `localhost:3306` từ chối kết nối. Cả hai lần dùng JDK 25.0.3 trên máy, biên dịch theo `release 21`. Lần thử với JDK mặc định lỗi `release version 21 not supported`. Lần biên dịch đầu với JDK 25 phát hiện thiếu kiểu generic của `PageResponse`, đã sửa và kiểm thử lại. Chạy lại ngày 08/12 với MySQL biệt lập: contextLoads đạt 1/1, toàn bộ suite đạt 7/7. |

### Kiểm thử MySQL ngày 08/12/2026

- MySQL 8.4 của máy đã nghe cổng `3306`, nhưng tài khoản cấu hình sẵn trong repo nhận lỗi `1045 Access denied`. Phiên test dùng MySQL 8.4.13 riêng trên `127.0.0.1:58370`, khởi tạo bằng `mysqld --no-defaults --initialize` với thư mục dữ liệu mới ngoài repo. Database `bluemoonbe1test94d142db9ad0` có tài khoản ứng dụng riêng với quyền `SELECT` trên database đó.
- [schema.sql](../../database/schema.sql) có `CREATE DATABASE IF NOT EXISTS bluemoon_db` và `USE bluemoon_db`. [seed_data.sql](../../database/seed_data.sql) cũng dùng `USE bluemoon_db` rồi chèn dữ liệu mẫu. Hai script không có lệnh `DROP`. Chỉ nạp bản schema trong bộ nhớ đã đổi cả hai tên đích sang database test. Test khởi động và test DTO đều chạy được với chín bảng rỗng. Instance 3306 và dữ liệu có sẵn được giữ nguyên.
- Phiên PowerShell dùng JDK 25.0.3 với Maven biên dịch theo `release 21`. Ba biến `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` và `SPRING_DATASOURCE_PASSWORD` có hiệu lực trong phiên chạy. URL JDBC chọn địa chỉ và tên database test. MySQL sinh mật khẩu cho tài khoản test và script giữ mật khẩu trong bộ nhớ. `application.properties` giữ nguyên và không đọc `DB_PASSWORD`.

| Lệnh đã chạy từ `backend` | Kết quả |
|---|---|
| `.\mvnw.cmd --batch-mode --no-transfer-progress --offline '-Dtest=BackendApplicationTests#contextLoads' test` | `BUILD SUCCESS`, 1/1 đạt. Hikari kết nối MySQL 8.4.13. |
| `.\mvnw.cmd --batch-mode --no-transfer-progress --offline test` | `BUILD SUCCESS`, 7/7 đạt gồm 1 test khởi động và 6 test DTO. 0 lỗi, 0 test bị bỏ qua. |

MySQL test đã được dừng sau khi chạy. GET danh sách căn hộ vẫn chờ D2.

## 6. Mô tả PR đề xuất

**Tiêu đề** `feat(be1): define account and residency API contracts`

- **Base** `develop`
- **Head** `feat/be1-contracts`
- **Người cần review** BE2, BE3 và FE. Gán tài khoản GitHub tương ứng khi mở PR.

- Đối chiếu luồng 1–2 với khung Spring Boot, JWT và schema MySQL. Bổ sung ma trận route, DTO, quyền và lỗi cùng JSON cho FE mock.
- Thêm DTO Java 21 để kiểm tra deserialize, validation và serialize. Chữ ký controller/service và route duyệt dùng để review.
- Nhờ BE2 review dữ liệu căn theo kỳ và D4, BE3 review D3 và dữ liệu tổng hợp, FE review JSON, phân trang, đăng ký và lỗi. Cả nhóm xác nhận D1–D2 trước khi mở route.
- ContextLoads đạt 1/1 và suite Maven đạt 7/7 với MySQL 8.4.13 biệt lập. Lệnh thực chạy và cấu hình kiểm thử nằm trong mục Kiểm thử MySQL.
