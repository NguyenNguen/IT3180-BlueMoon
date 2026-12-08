# BlueMoon | Bàn giao tích hợp tài khoản và cư trú

Nhánh `feat/be1-contracts` lấy từ `origin/develop` tại `9b4c912`. Đích PR là `develop`, theo quy ước trong [README](../../README.md#5-quy-ước-làm-việc-git-của-nhóm). Nhánh được làm trong worktree riêng. Đây là PR đầu tiên của chuỗi Backend 1. Các PR tính năng tiếp theo lấy base sau khi PR tiền nhiệm đã vào `develop`. Nếu cần làm sớm, ghi rõ PR phụ thuộc và base tạm trong mô tả PR.

## 1. Yêu cầu và quyết định

- **Đề bài yêu cầu.** Theo phần mô tả được cung cấp của “Đề tài bài tập lớn”, trang in 7 yêu cầu đăng nhập bằng tài khoản đã cung cấp, quản lý thông tin cá nhân và đổi mật khẩu. Trang 8 liệt kê đăng ký tài khoản. Luồng 2 bao gồm căn hộ, nhân khẩu, biến động, tạm trú và tạm vắng. Trang 6 mô tả phí theo diện tích sở hữu. Việc xét căn đủ điều kiện thu phí và xác định có người ở cần hai quy tắc riêng. Xe và tiện ích thuộc v2.0. Bản đề gốc chưa có trong checkout để đối chiếu trực tiếp.
- **Nhóm đã duyệt.** Chưa có quyết định D1–D4 được ghi nhận trong repo hoặc tài liệu đầu vào. Mục 2 ghi những gì đang có trên `develop`. Quyền truy cập trong ma trận vẫn cần nhóm xác nhận.
- **Đang đề xuất.** Mục 3–5 giữ hợp đồng và dữ liệu mock để các nhóm review. Mục 8 ghi hợp đồng tài khoản hiện có. Mục 9 ghi service căn hộ và cư dân đã triển khai cùng trạng thái pending của các route. Các DTO Java có thể kiểm thử độc lập.

| Quyết định | Đề xuất để review | Ai cần xác nhận và phần còn mở |
|---|---|---|
| D1. Đăng ký và cấp tài khoản | Người dùng gửi hồ sơ, backend lưu mật khẩu băm và tiếp nhận yêu cầu với 202. Tài khoản chưa đủ điều kiện đăng nhập cho đến khi người được nhóm giao quyền duyệt và cấp vai trò. Tài khoản quản trị đầu tiên cấp qua quy trình triển khai riêng. Đăng ký theo lời mời là phương án khác để nhóm xem xét. | BE1, BE2, BE3, FE chốt ai được gửi và duyệt, API duyệt, cách biểu diễn chờ duyệt/từ chối/khóa, cùng chính sách mật khẩu và hiệu lực JWT sau khi đổi. |
| D2. Quyền và dữ liệu được xem | Người đã xác thực thao tác trên hồ sơ của mình. Nhóm sẽ chỉ định quyền đọc/ghi căn hộ, hồ sơ cư dân và nhật ký riêng cho từng nghiệp vụ. | BE1, BE2, BE3, FE chốt ánh xạ vào role hiện có, đặc biệt role được phép đọc danh sách căn hộ và phạm vi dữ liệu cá nhân. |
| D3. Cư trú | Tách loại cư trú và đợt vắng mặt về mặt nghiệp vụ. Tạm vắng giữ liên kết căn. Quay về đóng đợt vắng. Chuyển đi kết thúc thời gian cư trú tại căn. | BE1, BE3, FE chốt chuyển căn, ngày hiệu lực, hồi tố, thời gian bắt đầu/kết thúc, xử lý quay về, điều kiện xung đột và trường thông tin bổ sung. Chốt có cần lưu người ghi nhận. |
| D4. Căn đang sử dụng và căn đủ điều kiện thu phí | Dùng `id`, `apartmentCode`, `areaM2` làm dữ liệu căn cơ bản. Xác định riêng trạng thái sử dụng, số người hiện diện và phạm vi thu của từng khoản theo kỳ. | BE1, BE2, BE3 chốt căn trống có thuộc kỳ thu cụ thể hay không, ngày hiệu lực và dữ liệu chụp tại kỳ. |

Nếu nhóm chọn chờ duyệt, phải ghi `is_active=false` một cách tường minh khi tiếp nhận vì schema mặc định `TRUE`. D1 cần chốt cách phân biệt hồ sơ chờ duyệt với tài khoản đã bị khóa. Chính sách thu hồi JWT sau khi đổi mật khẩu vẫn chờ D1. API đăng nhập trả 401 theo `ErrorResponse` khi thông tin xác thực sai hoặc tài khoản chưa hoạt động.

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

Bốn endpoint tài khoản đã mở theo mục 8. Service căn hộ và cư dân đã sẵn sàng theo mục 9. Các endpoint căn hộ, cư dân và biến động dưới đây vẫn là hợp đồng thiết kế. Tên trong hai cột Java mô tả thao tác, còn yêu cầu quyền nằm ở cột riêng. Trong chữ ký controller, `Principal` do Spring Security cấp, `Pageable` lấy từ query, các DTO request là `@Valid @RequestBody`. Biến `id`, `residentId`, `userId` lấy từ path. Controller trả `ResponseEntity<T>` theo kiểu và status trong bảng, dùng `ResponseEntity<Void>` cho 204. Service lấy `username` từ principal cho thao tác hồ sơ và nhật ký.

| Use case | HTTP | Request → response | Controller dự kiến | Service dự kiến | Quyền cần có | Lỗi dự kiến | Bên dùng |
|---|---|---|---|---|---|---|---|
| Đăng ký | `POST /api/auth/register` | `RegisterRequest` → 202 `RegistrationResponse` | `AuthController.register(RegisterRequest request)` | `RegistrationResponse AuthService.register(RegisterRequest request)` | Chủ thể được gửi hồ sơ theo D1. Chưa mở endpoint. | 400 dữ liệu sai, 409 trùng username | FE |
| Duyệt đăng ký nếu chọn phương án chờ duyệt | `POST /api/admin/users/{userId}/approval` | `ApproveRegistrationRequest` → 204, DTO và vai trò hợp lệ chờ D1–D2 | `AccountAdminController.approveRegistration(Principal principal, Long userId, ApproveRegistrationRequest request)` | `void AccountAdminService.approveRegistration(String actorUsername, Long userId, ApproveRegistrationRequest request)` | Quyền duyệt và cấp vai trò theo D1–D2 | 400, 401, 403, 404, 409 trạng thái không cho duyệt | FE |
| Đăng nhập | `POST /api/auth/login` | `LoginRequest` → 200 `LoginResponse` | `AuthController.login(LoginRequest request)` | `LoginResponse AuthService.login(LoginRequest request)` | Cho gửi ẩn danh. Tài khoản hợp lệ và được kích hoạt mới nhận JWT. | 400, 401 sai thông tin hoặc tài khoản chưa đủ điều kiện | FE |
| Xem hồ sơ mình | `GET /api/auth/me` | — → 200 `ProfileResponse` | `ProfileController.getProfile(Principal principal)` | `ProfileResponse ProfileService.getProfile(String username)` | Chủ tài khoản đang hoạt động, xác thực bằng JWT | 401, 404 hồ sơ không còn tồn tại | FE |
| Sửa hồ sơ mình | `PATCH /api/auth/me` | `UpdateProfileRequest` → 200 `ProfileResponse` | `ProfileController.updateProfile(Principal principal, UpdateProfileRequest request)` | `ProfileResponse ProfileService.updateProfile(String username, UpdateProfileRequest request)` | Chủ tài khoản đang hoạt động, xác thực bằng JWT | 400, 401, 404, 409 email trùng | FE |
| Đổi mật khẩu | `POST /api/auth/me/change-password` | `ChangePasswordRequest` → 204 | `ProfileController.changePassword(Principal principal, ChangePasswordRequest request)` | `void ProfileService.changePassword(String username, ChangePasswordRequest request)` | Chủ tài khoản đã xác thực và xác minh mật khẩu hiện tại | 400, 401 mật khẩu hiện tại sai hoặc phiên không hợp lệ, 404 | FE |
| Liệt kê, tìm căn theo mã | `GET /api/apartments?apartmentCode=1002&page=0&size=20` | Mã nếu có và phân trang → 200 `PageResponse<ApartmentResponse>` | `ApartmentController.listApartments(String apartmentCode, Pageable pageable)` | `PageResponse<ApartmentResponse> ApartmentService.listApartments(String apartmentCode, Pageable pageable)` | Quyền đọc danh sách căn theo D2 | 400 query sai, 401, 403 | FE, BE2, BE3 |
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

Các DTO Java 21 nằm trong [com.bluemoon.dto](../../backend/src/main/java/com/bluemoon/dto). [Be1DtoTests](../../backend/src/test/java/com/bluemoon/dto/Be1DtoTests.java) dùng Jackson và Jakarta Validation để kiểm tra dữ liệu đi qua các DTO. Kiểm tra này chạy độc lập với MVC, security và database. PATCH hồ sơ cá nhân bỏ qua trường vắng mặt hoặc `null` và báo 400 với chuỗi chỉ có khoảng trắng. Cách xóa email hoặc số điện thoại chờ nhóm chốt. DTO hồ sơ quản trị đi riêng theo D1–D2. Các trường liên hệ chủ hộ, CCCD, loại căn và trạng thái sử dụng/cư trú cần chốt mục đích xuất dữ liệu trước khi đưa vào response. Xem mục 9 về CCCD trong DTO ghi. MVC bỏ qua khóa ngoài DTO cập nhật hồ sơ. Ba trường có thể cập nhật là `fullName`, `email` và `phone`. Thông tin đăng nhập, mã cư dân và liên hệ trong các ví dụ đều là giá trị mock.

### Phạm vi đã chốt của Prompt 1

| Nhóm | DTO đã có mã Java | Controller / Service có chữ ký trong ma trận |
|---|---|---|
| Đăng ký và đăng nhập | `RegisterRequest`, `RegistrationResponse`, `LoginRequest`, `LoginResponse` | `AuthController` / `AuthService` |
| Hồ sơ và mật khẩu | `UpdateProfileRequest`, `ProfileResponse`, `ChangePasswordRequest` | `ProfileController` / `ProfileService` |
| Quản trị tài khoản | `ApproveRegistrationRequest` đang ở thiết kế, chờ D1–D2 | `AccountAdminController` / `AccountAdminService` |
| Căn hộ | `ApartmentCreateRequest`, `ApartmentUpdateRequest`, `ApartmentResponse` | `ApartmentController` / `ApartmentService` |
| Cư dân | `ResidentCreateRequest`, `ResidentUpdateRequest`, `ResidentResponse` | `ResidentController` / `ResidentService` |
| Biến động | `ResidencyEventRequest`, `ResidencyEventResponse` | `ResidencyEventController` / `ResidencyEventService` |
| Phân trang | `PageResponse<T>` | Dùng chung cho các thao tác liệt kê trong ma trận |

Tổng cộng 16 DTO có mã. `GET /api/apartments` nằm trong thiết kế và chờ D2 chốt quyền đọc danh sách căn trước khi đăng ký endpoint.

### Tài khoản

**Đăng ký đang chờ D1/D2.** Hai JSON dưới đây minh họa đề xuất chờ duyệt và phản hồi 202 cho FE. `POST /api/auth/register` hiện chưa có handler.

~~~json
{"username":"staff-mock","password":"<mật-khẩu-do-người-dùng-nhập>","fullName":"Cán bộ mẫu"}
~~~

~~~json
{"username":"staff-mock"}
~~~

`POST /api/auth/login` là route tài khoản duy nhất cho phép gọi ẩn danh. Ví dụ dưới đây minh họa request và phản hồi 200. FE dùng token thực trong header `Authorization: Bearer <token>` cho các thao tác hồ sơ.

~~~json
{"username":"staff-mock","password":"<mật-khẩu-do-người-dùng-nhập>"}
~~~

~~~json
{"token":"<jwt-mock>"}
~~~

`GET /api/auth/me` và `PATCH /api/auth/me` trả 200 với cùng cấu trúc hồ sơ. Ví dụ lần lượt là body PATCH và response. JWT xác định tài khoản cần đọc hoặc sửa.

~~~json
{"fullName":"Cán bộ mẫu","email":"staff@example.invalid"}
~~~

~~~json
{"id":7,"username":"staff-mock","fullName":"Cán bộ mẫu","email":"staff@example.invalid","phone":null}
~~~

`POST /api/auth/me/change-password` yêu cầu Bearer JWT và trả 204 với body rỗng khi thành công.

~~~json
{"currentPassword":"<mật-khẩu-hiện-tại>","newPassword":"<mật-khẩu-mới>"}
~~~

### Căn hộ và cư dân

`POST /api/apartments` đang pending D2. Hợp đồng dự kiến nhận payload sau và trả 201 với cấu trúc `ApartmentResponse`. Ví dụ PATCH chỉ cần `{"areaM2":72.00}`.

~~~json
{"apartmentCode":"1002","floor":10,"areaM2":70.50}
~~~

`GET /api/apartments?apartmentCode=1002&page=0&size=20` đang pending D2. Đây là JSON 200 dự kiến cho fixture tích hợp.

~~~json
{"items":[{"id":42,"apartmentCode":"1002","floor":10,"areaM2":70.50}],"page":0,"size":20,"totalElements":1}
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

409 khi PATCH hồ sơ bằng email đã thuộc tài khoản khác.

~~~json
{"timestamp":"2026-12-08 00:40:00","status":409,"error":"Dữ liệu bị trùng lặp","message":"Email đã được sử dụng.","path":"/api/auth/me"}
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
| `feat/be1-contracts` → `develop` | 16 DTO Java được biên dịch và dùng trong `Be1DtoTests`. Mock JSON dành cho FE. | D1–D4. Các lớp controller/service trong ma trận mới có chữ ký đề xuất. Chờ D2 trước khi mở GET danh sách căn. | `./mvnw.cmd --batch-mode --no-transfer-progress -Dtest=Be1DtoTests test` đạt 6/6. `./mvnw.cmd --batch-mode --no-transfer-progress test` đạt 6 test DTO và lỗi ở `BackendApplicationTests.contextLoads` vì MySQL tại `localhost:3306` từ chối kết nối. Cả hai lần dùng JDK 25.0.3 trên máy, biên dịch theo `release 21`. Lần thử với JDK mặc định lỗi `release version 21 not supported`. Lần biên dịch đầu với JDK 25 phát hiện thiếu kiểu generic của `PageResponse`, đã sửa và kiểm thử lại. Ngày 08/12, cả lượt chạy thường và lượt chạy clean với MySQL biệt lập đều đạt 1/1 contextLoads và 7/7 toàn bộ suite. |

### Kiểm thử MySQL ngày 08/12/2026

- MySQL 8.4 của máy đã nghe cổng `3306`, nhưng tài khoản cấu hình sẵn trong repo nhận lỗi `1045 Access denied`. Phiên test dùng MySQL 8.4.13 riêng trên `127.0.0.1:58370`, khởi tạo bằng `mysqld --no-defaults --initialize` với thư mục dữ liệu mới ngoài repo. Database `bluemoonbe1test94d142db9ad0` có tài khoản ứng dụng riêng với quyền `SELECT` trên database đó.
- [schema.sql](../../database/schema.sql) có `CREATE DATABASE IF NOT EXISTS bluemoon_db` và `USE bluemoon_db`. [seed_data.sql](../../database/seed_data.sql) cũng dùng `USE bluemoon_db` rồi chèn dữ liệu mẫu. Hai script không có lệnh `DROP`. Chỉ nạp bản schema trong bộ nhớ đã đổi cả hai tên đích sang database test. Test khởi động và test DTO đều chạy được với chín bảng rỗng. Instance 3306 và dữ liệu có sẵn được giữ nguyên.
- Phiên PowerShell dùng JDK 25.0.3 với Maven biên dịch theo `release 21`. Ba biến `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` và `SPRING_DATASOURCE_PASSWORD` có hiệu lực trong phiên chạy. URL JDBC chọn địa chỉ và tên database test. MySQL sinh mật khẩu cho tài khoản test và script giữ mật khẩu trong bộ nhớ. `application.properties` giữ nguyên và không đọc `DB_PASSWORD`.

| Lệnh đã chạy từ `backend` | Kết quả |
|---|---|
| `.\mvnw.cmd --batch-mode --no-transfer-progress --offline '-Dtest=BackendApplicationTests#contextLoads' test` | `BUILD SUCCESS`, 1/1 đạt. Hikari kết nối MySQL 8.4.13. |
| `.\mvnw.cmd --batch-mode --no-transfer-progress --offline test` | `BUILD SUCCESS`, 7/7 đạt gồm 1 test khởi động và 6 test DTO. 0 lỗi, 0 test bị bỏ qua. |

MySQL test đã được dừng sau khi chạy. GET danh sách căn hộ vẫn chờ D2.

### Chạy lại từ đầu để chốt Prompt 1 ngày 08/12/2026

Hướng dẫn ở mục 6 đã được chạy lại trên Windows với MySQL 8.4.13. Lần này Windows cấp cổng `57225` và script tạo database `bluemoonbe1testf942e8d3c4c6`. Tài khoản test chỉ có `SELECT`, schema có chín bảng và không nạp seed. MySQL test đã dừng sau cả hai lượt.

| Lệnh thực chạy từ `backend` | Kết quả |
|---|---|
| `.\mvnw.cmd --batch-mode --no-transfer-progress clean '-Dtest=BackendApplicationTests#contextLoads' test` | `BUILD SUCCESS`, 1/1 đạt. |
| `.\mvnw.cmd --batch-mode --no-transfer-progress clean test` | `BUILD SUCCESS`, 7/7 đạt. 0 lỗi, 0 test bị bỏ qua. |

## 6. Tái tạo MySQL test trên Windows

Dùng PowerShell 7, JDK hỗ trợ biên dịch Java 21, MySQL Server 8.4 đã cài và Maven Wrapper trong repo. Chạy từ thư mục gốc của worktree. Dùng `-AccountFlows` để nạp seed và chạy ca tài khoản, hoặc thêm `-ResidenceFlows` trên `feat/be1-apartments-residents` để kiểm thử căn hộ và cư dân. Điều chỉnh đường dẫn `-MysqlBin` và `-JdkHome` theo máy. Lần chạy Maven Wrapper đầu tiên có thể cần tải Maven và các phụ thuộc. Hai lượt kiểm thử dùng `clean` để biên dịch lại từ đầu.

1. Sao chép khối code trong phần “PowerShell để khởi tạo và kiểm thử” bên dưới vào file `run-be1-mysql-tests.ps1` trong `$env:TEMP`.
2. Chạy lệnh sau trong PowerShell. Script dùng các chương trình từ bản cài MySQL, tạo thư mục dữ liệu mới trong TEMP và tạo tài khoản ứng dụng riêng trong database test. Chế độ mặc định cấp `SELECT`. Chế độ kiểm thử nghiệp vụ cấp thêm `UPDATE` trên bảng `users`. `-ResidenceFlows` cấp `INSERT, UPDATE` trên `apartments` và `residents` của database test. Ba biến `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` được đặt trước Maven ngay trong tiến trình PowerShell đó. Mật khẩu do MySQL tạo và được giữ ngoài repo.

~~~powershell
& "$env:TEMP\run-be1-mysql-tests.ps1" -Worktree (Get-Location).Path -MysqlBin 'C:\Program Files\MySQL\MySQL Server 8.4\bin' -JdkHome 'C:\Program Files\Java\jdk-25.0.3'
~~~

3. Script lấy cổng trống từ Windows bằng cách bind `TcpListener` tới `127.0.0.1:0` rồi đọc cổng từ `$binding.LocalEndpoint`. Khi MySQL báo sẵn sàng, script kiểm tra listener bằng `Get-NetTCPConnection` và đối chiếu PID với tiến trình MySQL mới hoặc tiến trình con của nó. Dùng cổng trong dòng `MySQL 8.4 at 127.0.0.1:<port>` của **lần chạy hiện tại**. Nếu cần kiểm tra trong lúc chạy, đặt `$port` theo giá trị vừa in trong PowerShell khác rồi dùng lệnh sau.

~~~powershell
Get-NetTCPConnection -State Listen -LocalAddress 127.0.0.1 -LocalPort $port |
    Select-Object LocalAddress, LocalPort, OwningProcess
~~~

4. Script chạy `contextLoads` theo mặc định, `AccountFlowTests` với `-AccountFlows`, hoặc `ApartmentResidentTests` khi có `-ResidenceFlows`. Khi lượt đầu đạt, script chạy toàn bộ suite rồi dừng instance test. Kết quả và log Maven nằm trong thư mục TEMP mà script in ra.

<details>
<summary>PowerShell để khởi tạo và kiểm thử</summary>

~~~powershell
param(
    [string]$Worktree = (Get-Location).Path,
    [string]$MysqlBin = 'C:\Program Files\MySQL\MySQL Server 8.4\bin',
    [string]$JdkHome = $env:JAVA_HOME,
    [switch]$AccountFlows,
    [switch]$ResidenceFlows
)

$ErrorActionPreference = 'Stop'
$PSNativeCommandUseErrorActionPreference = $false
$mysql = Join-Path $mysqlBin 'mysql.exe'
$mysqld = Join-Path $mysqlBin 'mysqld.exe'
$mysqladmin = Join-Path $mysqlBin 'mysqladmin.exe'
$null = Get-Item -LiteralPath $mysql, $mysqld, $mysqladmin, (Join-Path $JdkHome 'bin/java.exe'), (Join-Path $worktree 'backend/mvnw.cmd')
$suffix = [guid]::NewGuid().ToString('N').Substring(0, 12)
$testRoot = Join-Path ([IO.Path]::GetTempPath()) "bluemoon-be1-$suffix"
$db = "bluemoonbe1test$suffix"
$appUser = "bluemoonbe1$suffix"
if (Test-Path -LiteralPath $testRoot) { throw 'The test data directory already exists.' }

$binding = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, 0)
$binding.Start()
try { $port = ([Net.IPEndPoint]$binding.LocalEndpoint).Port } finally { $binding.Stop() }
if ($port -eq 3306) { throw 'The test server requires a different port.' }

$schema = [IO.File]::ReadAllText((Join-Path $worktree 'database/schema.sql'))
$createPattern = '(?im)^CREATE DATABASE IF NOT EXISTS bluemoon_db\b'
$usePattern = '(?im)^USE bluemoon_db;[ \t]*\r?$'
if ([regex]::Matches($schema, $createPattern).Count -ne 1 -or [regex]::Matches($schema, $usePattern).Count -ne 1) {
    throw 'Unexpected database declarations in schema.sql.'
}
$testSchema = [regex]::Replace($schema, $createPattern, "CREATE DATABASE $db")
$testSchema = [regex]::Replace($testSchema, $usePattern, "USE $db;")
if ($testSchema -match '(?i)\bbluemoon_db\b') { throw 'Unexpected reference to the original database.' }

$null = New-Item -ItemType Directory -Path $testRoot
$data = Join-Path $testRoot 'data'
$initLog = Join-Path $testRoot 'mysql-init.log'
$serverLog = Join-Path $testRoot 'mysql-server.log'
$server = $null
$rootPassword = $null
$originalMavenEnv = @{
    JAVA_HOME = $env:JAVA_HOME
    MYSQL_PWD = $env:MYSQL_PWD
    SPRING_DATASOURCE_URL = $env:SPRING_DATASOURCE_URL
    SPRING_DATASOURCE_USERNAME = $env:SPRING_DATASOURCE_USERNAME
    SPRING_DATASOURCE_PASSWORD = $env:SPRING_DATASOURCE_PASSWORD
    BE1_ACCOUNT_TEST_DB = $env:BE1_ACCOUNT_TEST_DB
    BE1_RESIDENCE_TEST_DB = $env:BE1_RESIDENCE_TEST_DB
}
$client = @('--no-defaults', '--protocol=TCP', '--host=127.0.0.1', "--port=$port", '--connect-timeout=4', '--default-character-set=utf8mb4', '--batch', '--raw', '--skip-column-names')

function Read-GeneratedPassword([string[]]$rows, [string]$user) {
    foreach ($row in $rows) {
        $fields = $row -split [char]9
        if ($fields.Length -ge 3 -and $fields[0] -ceq $user) { return $fields[2] }
    }
    throw 'MySQL did not return a generated password.'
}

function Invoke-MavenTest([string]$name, [string[]]$arguments) {
    $logPath = Join-Path $testRoot "$name.log"
    $output = & .\mvnw.cmd --batch-mode --no-transfer-progress clean @arguments test 2>&1
    $testExit = $LASTEXITCODE
    $output | ForEach-Object { $_.ToString() } | Set-Content -LiteralPath $logPath -Encoding utf8
    Write-Host "$name (exit $testExit)"
    $output | ForEach-Object { $_.ToString() } |
        Where-Object { $_ -match 'Tests run:|BUILD (SUCCESS|FAILURE)|Caused by:|HikariPool-1.*(Added|Start completed)|Database version|^\[ERROR\] Failed to' } |
        Select-Object -Unique | Write-Host
    if ($testExit -ne 0) { throw "Maven failed for $name. See $logPath." }
}

try {
    & $mysqld --no-defaults --initialize "--datadir=$data" "--log-error=$initLog"
    if ($LASTEXITCODE -ne 0) { throw "Isolated MySQL initialization failed. See $initLog." }
    $rootMatch = [regex]::Match([IO.File]::ReadAllText($initLog), 'temporary password is generated for root@localhost:\s*(?<pwd>[^\r\n]+)')
    if (!$rootMatch.Success) { throw 'The isolated server did not generate a temporary root credential.' }
    $rootPassword = $rootMatch.Groups['pwd'].Value.Trim()

    $serverArgs = @(
        '--no-defaults', ('--datadir="{0}"' -f $data), ('--log-error="{0}"' -f $serverLog),
        '--bind-address=127.0.0.1', "--port=$port", '--mysqlx=OFF', '--skip-log-bin'
    )
    $server = Start-Process -FilePath $mysqld -ArgumentList $serverArgs -WindowStyle Hidden -PassThru
    $ready = $false
    $deadline = (Get-Date).AddSeconds(45)
    while ((Get-Date) -lt $deadline) {
        $server.Refresh()
        if ($server.HasExited) { throw "Isolated MySQL exited during startup. See $serverLog." }
        if ((Test-Path -LiteralPath $serverLog) -and (Select-String -LiteralPath $serverLog -SimpleMatch 'ready for connections.' -Quiet)) {
            $ready = $true
            break
        }
        Start-Sleep -Milliseconds 400
    }
    if (!$ready) { throw "Isolated MySQL did not become ready. See $serverLog." }
    $listener = Get-NetTCPConnection -State Listen -LocalPort $port -LocalAddress 127.0.0.1 -ErrorAction Stop
    $listenerProcess = Get-CimInstance Win32_Process -Filter "ProcessId=$($listener.OwningProcess)"
    if (!$listenerProcess -or $listenerProcess.ExecutablePath -ne $mysqld -or
        !$listenerProcess.CommandLine.Contains($data) -or
        ($listenerProcess.ProcessId -ne $server.Id -and $listenerProcess.ParentProcessId -ne $server.Id)) {
        throw 'The listener does not belong to the isolated test process or its child.'
    }

    $env:MYSQL_PWD = $rootPassword
    $rootResult = & $mysql @client --user=root --connect-expired-password "--execute=ALTER USER 'root'@'localhost' IDENTIFIED BY RANDOM PASSWORD;"
    if ($LASTEXITCODE -ne 0) { throw 'Rotating the isolated root credential failed.' }
    $rootPassword = Read-GeneratedPassword $rootResult 'root'
    Remove-Item -LiteralPath $initLog
    $env:MYSQL_PWD = $rootPassword

    $null = & $mysql @client --user=root "--execute=$testSchema"
    if ($LASTEXITCODE -ne 0) { throw 'Importing the isolated schema failed.' }
    $appSql = "CREATE USER '$appUser'@'127.0.0.1' IDENTIFIED BY RANDOM PASSWORD; GRANT SELECT ON $db.* TO '$appUser'@'127.0.0.1';"
    if ($AccountFlows -or $ResidenceFlows) {
        $seed = [IO.File]::ReadAllText((Join-Path $worktree 'database/seed_data.sql'))
        if ([regex]::Matches($seed, $usePattern).Count -ne 1) { throw 'Unexpected database declarations in seed_data.sql.' }
        $testSeed = [regex]::Replace($seed, $usePattern, "USE $db;")
        if ($testSeed -match '(?i)\bbluemoon_db\b') { throw 'Unexpected reference to the original database in seed.' }

        $testSeed | & $mysql @client --user=root
        if ($LASTEXITCODE -ne 0) { throw 'Importing the isolated seed failed.' }
        $appSql += " GRANT UPDATE ON $db.users TO '$appUser'@'127.0.0.1';"
    }
    if ($ResidenceFlows) {
        $appSql += " GRANT INSERT, UPDATE ON $db.apartments TO '$appUser'@'127.0.0.1';"
        $appSql += " GRANT INSERT, UPDATE ON $db.residents TO '$appUser'@'127.0.0.1';"
    }
    $appResult = & $mysql @client --user=root "--execute=$appSql"
    if ($LASTEXITCODE -ne 0) { throw 'Creating the isolated test account failed.' }
    $appPassword = Read-GeneratedPassword $appResult $appUser

    $env:MYSQL_PWD = $appPassword
    $tableCount = & $mysql @client "--user=$appUser" "--database=$db" '--execute=SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE();'
    if ($LASTEXITCODE -ne 0 -or $tableCount -ne '9') { throw 'The application account could not see all nine test tables.' }
    $env:BE1_ACCOUNT_TEST_DB = if ($AccountFlows) { $db }
    $env:BE1_RESIDENCE_TEST_DB = if ($ResidenceFlows) { $db }
    if ($AccountFlows -or $ResidenceFlows) {
        $grants = & $mysql @client "--user=$appUser" "--database=$db" '--execute=SHOW GRANTS FOR CURRENT_USER;'
        if ($LASTEXITCODE -ne 0) { throw 'Reading isolated test grants failed.' }
        $grants | Write-Host
    }
    Write-Host "MySQL 8.4 at 127.0.0.1:$port, database $db, nine tables, account flows: $AccountFlows, residence flows: $ResidenceFlows. Logs: $testRoot"

    $env:MYSQL_PWD = $null
    $env:SPRING_DATASOURCE_URL = ('jdbc:mysql://127.0.0.1:{0}/{1}?useSSL=false&serverTimezone=Asia/Ho_Chi_Minh&allowPublicKeyRetrieval=true' -f $port, $db)
    $env:SPRING_DATASOURCE_USERNAME = $appUser
    $env:SPRING_DATASOURCE_PASSWORD = $appPassword
    $env:JAVA_HOME = $JdkHome
    Push-Location (Join-Path $worktree 'backend')
    try {
        if ($ResidenceFlows) {
            Invoke-MavenTest 'apartment-resident-flows' @('-Dtest=ApartmentResidentTests')
        } elseif ($AccountFlows) {
            Invoke-MavenTest 'account-flows' @('-Dtest=AccountFlowTests')
        } else {
            Invoke-MavenTest 'contextLoads' @('-Dtest=BackendApplicationTests#contextLoads')
        }
        Invoke-MavenTest 'suite' @()
    } finally {
        Pop-Location
    }
} finally {
    if ($null -ne $server -and !$server.HasExited) {
        $env:MYSQL_PWD = $rootPassword
        & $mysqladmin --no-defaults --protocol=TCP --host=127.0.0.1 "--port=$port" --connect-timeout=4 --user=root shutdown
        if (!$server.WaitForExit(5000)) {
            $ownProcesses = Get-CimInstance Win32_Process -Filter "Name='mysqld.exe'" |
                Where-Object { $_.ExecutablePath -eq $mysqld -and $_.CommandLine -and $_.CommandLine.Contains($data) }
            $ownProcesses | Sort-Object { $_.ProcessId -eq $server.Id } | ForEach-Object {
                Stop-Process -Id $_.ProcessId -ErrorAction SilentlyContinue
            }
            $null = $server.WaitForExit(5000)
        }
        Write-Host 'Isolated MySQL stopped.'
    }
    foreach ($name in $originalMavenEnv.Keys) {
        [Environment]::SetEnvironmentVariable($name, $originalMavenEnv[$name], 'Process')
    }
}
~~~

</details>

### Quyền database cho PR tính năng

Prompt 1 đã chạy với `SELECT`. Các test nghiệp vụ ghi trong PR sau phải dùng tài khoản có quyền ghi trên **database test riêng**. Cấp `INSERT` và `UPDATE` theo các thao tác mà ca kiểm thử thực hiện, và chỉ cấp `DELETE` khi test có bước dọn dữ liệu cần quyền đó. Tạo schema bằng tài khoản thiết lập riêng. Các quyền này phục vụ kiểm thử database. Quyền gọi API theo vai trò vẫn được quyết định ở D2.

## 7. Mô tả PR đề xuất

**Tiêu đề** `feat(be1): define account and residency API contracts`

- **Base** `develop`
- **Head** `feat/be1-contracts`
- **Người cần review** BE2, BE3 và FE

### Nội dung thay đổi

- Đối chiếu luồng tài khoản và cư trú với Spring Boot, JWT, schema MySQL và chuẩn lỗi trong repo. Bổ sung ma trận route, DTO, service, quyền, lỗi và bên dùng cùng JSON để FE mock.
- Thêm 16 DTO Java 21 và 6 test cho deserialize, validation và serialize. Bảng phạm vi liệt kê các DTO có mã và các chữ ký controller/service thiết kế. `GET /api/apartments` chờ D2 chốt quyền đọc danh sách căn.
- Bổ sung cách tạo MySQL test trên Windows và chạy từ đầu bằng Maven Wrapper. PR sau có test ghi sẽ dùng tài khoản có quyền ghi phù hợp trên database test riêng.

### Kiểm thử

- `BackendApplicationTests.contextLoads` đạt **1/1**. Toàn bộ suite đạt **7/7**, với 0 lỗi và 0 test bị bỏ qua.
- MySQL 8.4.13 biệt lập, chín bảng từ schema và không nạp seed. Lệnh đã chạy và cách lấy cổng động nằm ở mục 5–6 của tài liệu bàn giao.

### Nội dung cần review

- **BE2** xác nhận dữ liệu căn hộ và diện tích theo kỳ, cùng quy tắc xác định căn thuộc diện thu ở D4.
- **BE3** xác nhận biến động cư trú ở D3 và dữ liệu cần cho tổng hợp.
- **FE** review payload mock, phân trang, lỗi và luồng đăng ký. Cả nhóm xác nhận D1–D2 trước khi mở các route tương ứng.

## 8. Prompt 2 | Tài khoản đang hoạt động

**PR 2 phụ thuộc PR 1.** Base tạm của PR 2 là `feat/be1-contracts`, head là `feat/be1-accounts`. Nhánh được tách tại `86d7a3b`, sau commit DTO `497191b` và commit chốt bàn giao. Khi PR 1 vào `develop`, đồng bộ nhánh tài khoản với `develop` và chuyển base PR 2 sang `develop`.

| API | Trạng thái và hợp đồng hiện tại |
|---|---|
| `POST /api/auth/login` | Đã mở, cho phép gọi ẩn danh. 200 với `{"token":"<jwt>"}` khi `is_active=true` và đúng mật khẩu. 400 nếu JSON hoặc trường bắt buộc không hợp lệ. 401 với cùng thông báo khi sai username, sai mật khẩu hoặc tài khoản không hoạt động. |
| `GET /api/auth/me` | Đã mở, yêu cầu Bearer JWT. 200 với `id`, `username`, `fullName`, `email`, `phone` của principal. 401 nếu xác thực không hợp lệ và 404 nếu hồ sơ không còn tồn tại khi service đọc. |
| `PATCH /api/auth/me` | Đã mở, yêu cầu Bearer JWT. 200 với cùng cấu trúc GET. Chỉ cập nhật `fullName`, `email`, `phone`. Trường vắng mặt hoặc `null` giữ giá trị hiện có. 400 với JSON hoặc trường sai, 401 nếu xác thực không hợp lệ, 404 nếu hồ sơ không còn tồn tại khi service đọc và 409 nếu email đã thuộc tài khoản khác. |
| `POST /api/auth/me/change-password` | Đã mở, yêu cầu Bearer JWT. 204 với body rỗng sau khi xác minh mật khẩu hiện tại và lưu hash BCrypt mới. 400 với JSON hoặc trường sai, hoặc mật khẩu mới vượt 72 byte UTF-8. 401 nếu xác thực hoặc mật khẩu hiện tại không hợp lệ. 404 nếu hồ sơ không còn tồn tại khi service đọc. |
| `POST /api/auth/register` | Pending D1/D2. 401 nếu chưa xác thực. 404 nếu JWT hợp lệ vì route chưa được khai báo. |
| `POST /api/admin/users/{userId}/approval` | Pending D1/D2. 401 nếu chưa xác thực. 404 nếu JWT hợp lệ vì route chưa được khai báo. |

Các lỗi tài khoản dùng `ErrorResponse` với `timestamp`, `status`, `error`, `message` và `path`. Lỗi validation trường thêm `fieldErrors`. Login chỉ trả token. Response hồ sơ chỉ trả năm trường liệt kê ở trên. Schema MySQL dùng `UNIQUE` cho `username` và `email`. Khi PATCH email, service kiểm tra email của tài khoản khác và ràng buộc DB bảo vệ cả trường hợp ghi đồng thời.

**JWT đã cấp.** Filter tải lại người dùng từ MySQL mỗi lần nhận Bearer JWT. Sau khi `is_active` chuyển sang `false`, token cũ nhận 401 từ request tiếp theo. Nếu tài khoản được bật lại khi token còn hạn, token đó dùng được trở lại. Đổi mật khẩu chỉ cập nhật hash, nên JWT cũ vẫn dùng được đến khi hết hạn nếu tài khoản còn hoạt động. Login bằng mật khẩu cũ nhận 401. Cơ chế hiện tại kiểm tra chữ ký, hạn, username và trạng thái hoạt động. Chính sách thu hồi phiên vẫn chờ D1.

**Điều kiện hoàn tất đăng ký.** D1 cần chốt hình thức cấp tài khoản, người được đăng ký và phê duyệt, trạng thái chờ duyệt hoặc bị khóa, chính sách mật khẩu và cách cấp tài khoản đầu tiên ở môi trường phát triển. D2 cần chốt quyền cấp vai trò và vai trò ban đầu. Giá trị `MANAGER` mặc định của cột `users.role` chỉ là mặc định của schema. Khi có quyết định, bổ sung luồng khởi tạo phát triển nhận mật khẩu do người thiết lập cung cấp, rồi kiểm thử đăng ký trùng và quyền ban đầu qua API. Hiện có thể thử luồng độc lập bằng fixture MySQL riêng ở mục dưới với mật khẩu sinh trong lúc chạy test.

### Chạy ca tài khoản với MySQL riêng

Sao chép script ở mục 6 vào TEMP rồi chạy từ thư mục gốc của `feat/be1-accounts`.

~~~powershell
& "$env:TEMP\run-be1-mysql-tests.ps1" -Worktree (Get-Location).Path -MysqlBin 'C:\Program Files\MySQL\MySQL Server 8.4\bin' -JdkHome 'C:\Program Files\Java\jdk-25.0.3' -AccountFlows
~~~

Script nạp `schema.sql` và `seed_data.sql` vào instance MySQL mới trên loopback với cổng động. Tài khoản ứng dụng test có `SELECT` trên database test và `UPDATE` trên bảng `users`. Tài khoản thiết lập nạp seed. [AccountFlowTests](../../backend/src/test/java/com/bluemoon/account/AccountFlowTests.java) xác minh tên database trước khi ghi, gán hash BCrypt cho mật khẩu test sinh ngẫu nhiên trên các bản ghi `admin`, `manager1`, `ketoan1` và `pending_user`, rồi khôi phục hash mẫu. Script dừng MySQL test sau khi chạy.

### Kết quả kiểm thử ngày 08/12/2026

MySQL 8.4.13 riêng, dữ liệu từ seed và JDK 25.0.3 biên dịch theo `release 21`. Cả hai lượt chạy lệnh từ `backend` đều thành công.

| Lệnh | Kết quả |
|---|---|
| `.\mvnw.cmd --batch-mode --no-transfer-progress clean '-Dtest=AccountFlowTests' test` | **8/8 đạt**. MockMvc chạy với filter chain thật. Bao phủ đăng nhập đúng/sai, tài khoản không hoạt động, thiếu token, hồ sơ theo JWT, response không có password/hash, email trùng, đổi mật khẩu và giới hạn BCrypt. Kiểm tra JWT cũ khi khóa, mở khóa và đổi mật khẩu, cùng route pending và ràng buộc unique username/email trong MySQL. |
| `.\mvnw.cmd --batch-mode --no-transfer-progress clean test` | **15/15 đạt**. Gồm 8 test tài khoản, 6 test DTO và 1 test khởi động. 0 lỗi và 0 test bị bỏ qua. |

## 9. Prompt 3 | Căn hộ và cư dân

**PR 3 phụ thuộc PR 2.** Base review tạm là `feat/be1-accounts` tại `406f6d8`. Head là `feat/be1-apartments-residents`. PR 3 dùng đăng nhập và filter chain thật từ PR 2 để kiểm tra các route đang đóng. Khi `develop` có PR 2 và các DTO cần dùng, đồng bộ nhánh rồi chuyển base review sang `develop`.

| Phạm vi | Đã có trong backend | HTTP hiện tại |
|---|---|---|
| Căn hộ | `ApartmentService` liệt kê, lọc chính xác theo mã, xem theo id, tạo và sửa các trường cơ bản. | `GET /api/apartments`, `GET /api/apartments/{id}`, `POST /api/apartments`, `PATCH /api/apartments/{id}` pending D2. |
| Cư dân | `ResidentService` liệt kê theo id căn, xem theo id, tạo hồ sơ tại căn đã tồn tại và sửa thông tin cơ bản. | `GET /api/residents`, `GET /api/residents/{id}`, `POST /api/residents`, `PATCH /api/residents/{id}` pending D2. |
| Biến động | Giữ hợp đồng thiết kế hiện có. | Tạo và đọc nhật ký pending D2/D3. |

Chưa có ánh xạ quyền đọc hoặc ghi theo vai trò. `ApartmentController` và `ResidentController` chờ D2. Với tám route CRUD trên, filter trả 401 khi thiếu token và Spring MVC trả 404 khi có JWT hợp lệ vì chưa có handler. Sau khi D2 được ghi nhận, nối controller vào các service, kiểm tra account có quyền, account thiếu quyền và request thiếu token. Các mã 200/201/400/403/404/409 trong ma trận mục 3 mô tả hợp đồng mục tiêu.

### Ví dụ tích hợp cho FE, BE2 và BE3

Đề nghị FE và BE2 xác nhận fixture `id=42`, `apartmentCode="1002"`, tầng 10, diện tích `70.50` m². Mã là chuỗi. GET dự kiến dùng tham số `apartmentCode=1002`. Seed hiện tại có một bản ghi khác với mã `P1002`, id `3` và diện tích `90.00` m². Bộ lọc đối chiếu toàn mã theo collation MySQL và không thêm tiền tố. Dùng id từ response để tra cứu sau đó.

~~~json
{"items":[{"id":42,"apartmentCode":"1002","floor":10,"areaM2":70.50}],"page":0,"size":20,"totalElements":1}
~~~

BE2/BE3 trong cùng backend có thể inject `ApartmentService` và gọi `getSummary(apartmentId)`. `ApartmentSummary` có đúng `id`, `apartmentCode` và `areaM2`. Response cư dân dùng DTO riêng. `areaM2` dùng `BigDecimal` và cột `DECIMAL(8,2)`. Tóm tắt hiện trả dữ liệu hiện thời của căn. Việc chụp diện tích theo kỳ là một phần quyết định D4.

~~~json
{"id":42,"apartmentCode":"1002","areaM2":70.50}
~~~

Cả hai danh sách dùng thứ tự `id ASC`, trang đầu là 0, mặc định 20 và tối đa 100. Mã không khớp hoặc trang vượt phạm vi trả `items: []` với tổng tương ứng. Lọc cư dân theo căn đã có mà chưa có cư dân trả trang rỗng. Id căn không tồn tại phát sinh lỗi 404 ở lớp service.

### Toàn vẹn dữ liệu và quyết định mở

- Tái dùng ràng buộc MySQL `UNIQUE` của mã căn và CCCD, cùng khóa ngoại `residents.apartment_id`. Khi nối HTTP, lỗi ràng buộc unique trả 409 qua bộ xử lý lỗi hiện có. Cột CCCD là `VARCHAR(20) UNIQUE` cho phép nhiều `NULL`. DTO ghi giữ CCCD dạng chuỗi để bảo toàn số 0 đầu, bỏ qua CCCD vắng hoặc `null` khi PATCH, và từ chối chuỗi trắng. Response cư dân và bản tóm tắt căn không có CCCD. D2 vẫn cần chốt quyền thao tác với dữ liệu này trước khi mở route.
- Schema được giữ nguyên. Khi tạo bản ghi, các cột ngoài DTO dùng mặc định hiện có của schema. PATCH căn hoặc cư dân không cập nhật trạng thái cư trú hay sử dụng căn. Không có thao tác xóa trong phạm vi này. Schema hiện có các khóa ngoại xóa dây chuyền, nên mọi đề xuất xóa sau này cần bảo toàn nhật ký cư trú và dữ liệu thu phí.
- **D3** cần chốt ngày hiệu lực chuyển căn và biến động, cách đóng đợt tạm vắng, và cách đếm người theo hai chỉ tiêu thuộc căn và đang hiện diện. Danh sách hiện lọc theo liên kết `apartment_id`, gồm cả bản ghi tạm vắng nếu vẫn còn liên kết, và không tính số người hiện diện.
- **D4** cần chốt căn trống có thuộc phạm vi từng khoản thu và kỳ thu hay không, cùng thời điểm chụp dữ liệu. Service không suy ra trạng thái căn từ số người hiện diện và không đưa quyết định thu phí vào `ApartmentSummary`.

### Kiểm thử với MySQL riêng

Lấy script trong mục 6, chạy tại thư mục gốc của nhánh với `-AccountFlows -ResidenceFlows`. Fixture cư trú tạo căn 42 trong giao dịch test rồi rollback. Script nạp seed hiện có, cấp `SELECT` trên database test, `UPDATE` trên `users` cho fixture JWT, và `INSERT, UPDATE` trên `apartments` cùng `residents`. Cấu hình này không cần quyền `DELETE`.

| Lệnh đã chạy từ `backend` ngày 08/12/2026 | Kết quả |
|---|---|
| `.\mvnw.cmd --batch-mode --no-transfer-progress clean '-Dtest=ApartmentResidentTests' test` | **10/10 đạt**. Kiểm tra tìm mã, phân trang, tóm tắt, ghi dữ liệu, diện tích sai, mã căn/CCCD trùng, căn không tồn tại, khóa ngoại MySQL và tám route pending qua filter chain thật. |
| `.\mvnw.cmd --batch-mode --no-transfer-progress clean test` | **25/25 đạt** trên MySQL 8.4.13. Không có test lỗi hoặc bị bỏ qua. Instance test đã dừng. |
