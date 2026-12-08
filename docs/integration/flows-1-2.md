# BlueMoon | Bàn giao tích hợp tài khoản và cư trú

Nhánh `feat/be1-contracts` lấy từ `origin/develop` tại `9b4c912`. Đích PR là `develop`, theo quy ước trong [README](../../README.md#5-quy-ước-làm-việc-git-của-nhóm). Nhánh được làm trong worktree riêng. Đây là PR đầu tiên của chuỗi Backend 1. Các PR tính năng tiếp theo lấy base sau khi PR tiền nhiệm đã vào `develop`. Nếu cần làm sớm, ghi rõ PR phụ thuộc và base tạm trong mô tả PR.

## 1. Yêu cầu và quyết định

- **Đề bài yêu cầu.** Theo phần mô tả được cung cấp của “Đề tài bài tập lớn”, trang in 7 yêu cầu đăng nhập bằng tài khoản đã cung cấp, quản lý thông tin cá nhân và đổi mật khẩu. Trang 8 liệt kê đăng ký tài khoản. Luồng 2 bao gồm căn hộ, nhân khẩu, biến động, tạm trú và tạm vắng. Trang 6 mô tả phí theo diện tích sở hữu. Việc xét căn đủ điều kiện thu phí và xác định có người ở cần hai quy tắc riêng. Xe và tiện ích thuộc v2.0. Bản đề gốc chưa có trong checkout để đối chiếu trực tiếp.
- **BE1 đã xác nhận.** D1 và D2 ở mục 11, quy tắc tạm vắng/quay về ở mục 10. D4, kiêm nhiệm và các quyền/nghiệp vụ chưa liệt kê vẫn mở. Mục 2 ghi nền hiện có trên `develop`.
- **Đang đề xuất.** Mục 3–5 giữ hợp đồng và dữ liệu mock để các nhóm review. Mục 8 ghi hợp đồng tài khoản hiện có. Mục 9 ghi service căn hộ và cư dân đã triển khai cùng trạng thái pending của các route. Các DTO Java có thể kiểm thử độc lập.

| Quyết định | Đề xuất để review | Ai cần xác nhận và phần còn mở |
|---|---|---|
| D1. Đăng ký và cấp tài khoản | **BE1 đã xác nhận.** Đăng ký chờ duyệt, chưa gán vai trò và chưa kích hoạt. Quản trị gán vai trò, kích hoạt khi duyệt và có thể khóa tài khoản. | Xem mục 11 về API, bootstrap dev và phiên JWT. |
| D2. Quyền và dữ liệu được xem | **BE1 đã xác nhận.** Kế toán xem danh sách căn ba trường. Cán bộ cư trú xem, sửa hồ sơ và ghi biến động. Quản trị duyệt, gán vai trò, kích hoạt và khóa. | Mục 11 ghi quyền chi tiết và API đã kiểm thử. Tạo/sửa căn, tạo cư dân, CCCD đầy đủ, lịch sử đầy đủ và kiêm nhiệm vẫn mở. |
| D3. Cư trú | **BE1 xác nhận quy tắc tạm vắng/quay về.** Cư dân tạm vắng vẫn thuộc căn và giữ loại cư trú. Ngày đi là ngày đầu tính vắng. Ngày thực tế quay về là ngày đầu tính có mặt. Ngày dự kiến về để tham khảo. | Chuyển căn, chuyển đi, khai tử, lịch sử liên kết căn và yêu cầu ghi người thao tác vẫn là các quyết định riêng. API chờ D2. |
| D4. Căn đang sử dụng và căn đủ điều kiện thu phí | Dùng `id`, `apartmentCode`, `areaM2` làm dữ liệu căn cơ bản. Xác định riêng trạng thái sử dụng, số người hiện diện và phạm vi thu của từng khoản theo kỳ. | BE1, BE2, BE3 chốt căn trống có thuộc kỳ thu cụ thể hay không, ngày hiệu lực và dữ liệu chụp tại kỳ. |

Theo D1, đăng ký ghi rõ `is_active=false` và `role=NULL` để phân biệt với tài khoản đã có vai trò bị khóa. Chính sách thu hồi JWT sau khi đổi mật khẩu vẫn chờ D1. API đăng nhập trả 401 theo `ErrorResponse` khi thông tin xác thực sai hoặc tài khoản chưa hoạt động.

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

Mục 11 là trạng thái HTTP hiện hành. Mục 8 ghi mốc tài khoản trước D1/D2. Service căn hộ và cư dân đã sẵn sàng theo mục 9. Mục 10 ghi service lịch sử, tạm vắng, quay về và truy vấn hiện diện. Mục 11 ghi quyền và API đã mở. Các hàng bên dưới mô tả hợp đồng của từng thao tác. Tên trong hai cột Java mô tả thao tác, còn yêu cầu quyền nằm ở cột riêng. Trong chữ ký controller, `Principal` do Spring Security cấp, `Pageable` lấy từ query, các DTO request là `@Valid @RequestBody`. Biến `id`, `residentId`, `userId` lấy từ path. Controller trả `ResponseEntity<T>` theo kiểu và status trong bảng, dùng `ResponseEntity<Void>` cho 204. Service hồ sơ lấy `username` từ principal. Việc ghi người thao tác vào nhật ký cư trú chờ nhóm quyết định.

| Use case | HTTP | Request → response | Controller dự kiến | Service dự kiến | Quyền cần có | Lỗi dự kiến | Bên dùng |
|---|---|---|---|---|---|---|---|
| Đăng ký | `POST /api/auth/register` | `RegisterRequest` → 202 `RegistrationResponse` | `AuthController.register(RegisterRequest request)` | `RegistrationResponse AuthService.register(RegisterRequest request)` | Đã mở cho người gửi ẩn danh theo D1. | 400 dữ liệu sai, 409 trùng username | FE |
| Duyệt đăng ký nếu chọn phương án chờ duyệt | `POST /api/admin/users/{userId}/approval` | `ApproveRegistrationRequest` → 204, DTO và vai trò hợp lệ chờ D1–D2 | `AccountAdminController.approveRegistration(Long id, ApproveRegistrationRequest request)` | `void AccountAdminService.approveRegistration(Long id, AccountRole role)` | Đã mở cho ADMIN | 400, 401, 403, 404, 409 trạng thái không cho duyệt | FE |
| Đăng nhập | `POST /api/auth/login` | `LoginRequest` → 200 `LoginResponse` | `AuthController.login(LoginRequest request)` | `LoginResponse AuthService.login(LoginRequest request)` | Cho gửi ẩn danh. Tài khoản hợp lệ và được kích hoạt mới nhận JWT. | 400, 401 sai thông tin hoặc tài khoản chưa đủ điều kiện | FE |
| Xem hồ sơ mình | `GET /api/auth/me` | — → 200 `ProfileResponse` | `ProfileController.getProfile(Principal principal)` | `ProfileResponse ProfileService.getProfile(String username)` | Chủ tài khoản đang hoạt động, xác thực bằng JWT | 401, 404 hồ sơ không còn tồn tại | FE |
| Sửa hồ sơ mình | `PATCH /api/auth/me` | `UpdateProfileRequest` → 200 `ProfileResponse` | `ProfileController.updateProfile(Principal principal, UpdateProfileRequest request)` | `ProfileResponse ProfileService.updateProfile(String username, UpdateProfileRequest request)` | Chủ tài khoản đang hoạt động, xác thực bằng JWT | 400, 401, 404, 409 email trùng | FE |
| Đổi mật khẩu | `POST /api/auth/me/change-password` | `ChangePasswordRequest` → 204 | `ProfileController.changePassword(Principal principal, ChangePasswordRequest request)` | `void ProfileService.changePassword(String username, ChangePasswordRequest request)` | Chủ tài khoản đã xác thực và xác minh mật khẩu hiện tại | 400, 401 mật khẩu hiện tại sai hoặc phiên không hợp lệ, 404 | FE |
| Liệt kê, tìm căn theo mã | `GET /api/apartments?apartmentCode=1002&page=0&size=20` | Mã nếu có và phân trang → 200 `PageResponse<ApartmentSummary>` | `ApartmentController.listApartments(String apartmentCode, int page, int size)` | `PageResponse<ApartmentResponse> ApartmentService.listApartments(String apartmentCode, Pageable pageable)` | Đã mở cho ACCOUNTANT | 400 query sai, 401, 403 | FE, BE2, BE3 |
| Xem căn theo id | `GET /api/apartments/{id}` | id nội bộ → 200 `ApartmentResponse` | `ApartmentController.getApartment(Long id)` | `ApartmentResponse ApartmentService.getApartment(Long id)` | Quyền đọc chi tiết căn theo D2 | 400, 401, 403, 404 | FE |
| Tạo căn | `POST /api/apartments` | `ApartmentCreateRequest` → 201 `ApartmentResponse` | `ApartmentController.createApartment(ApartmentCreateRequest request)` | `ApartmentResponse ApartmentService.createApartment(ApartmentCreateRequest request)` | Quyền ghi căn theo D2 | 400, 401, 403, 409 mã căn trùng | FE |
| Sửa căn | `PATCH /api/apartments/{id}` | id + `ApartmentUpdateRequest` → 200 `ApartmentResponse` | `ApartmentController.updateApartment(Long id, ApartmentUpdateRequest request)` | `ApartmentResponse ApartmentService.updateApartment(Long id, ApartmentUpdateRequest request)` | Quyền ghi căn theo D2 | 400, 401, 403, 404, 409 mã căn trùng | FE |
| Tra cứu cư dân theo căn | `GET /api/residents?apartmentId=42&page=0&size=20` | id căn bắt buộc và phân trang → 200 `PageResponse<ResidentResponse>` | `ResidentController.listResidents(Long apartmentId, Pageable pageable)` | `PageResponse<ResidentResponse> ResidentService.listResidents(Long apartmentId, Pageable pageable)` | Đã mở cho MANAGER | 400, 401, 403, 404 căn chưa có | FE |
| Xem cư dân theo id | `GET /api/residents/{id}` | id cư dân → 200 `ResidentResponse` | `ResidentController.getResident(Long id)` | `ResidentResponse ResidentService.getResident(Long id)` | Đã mở cho MANAGER | 400, 401, 403, 404 | FE |
| Tạo hồ sơ cư dân | `POST /api/residents` | `ResidentCreateRequest` → 201 `ResidentResponse` | `ResidentController.createResident(ResidentCreateRequest request)` | `ResidentResponse ResidentService.createResident(ResidentCreateRequest request)` | Quyền ghi hồ sơ cư dân theo D2 | 400, 401, 403, 404 căn chưa có | FE |
| Sửa hồ sơ cư dân | `PATCH /api/residents/{id}` | id + `ResidentUpdateRequest` → 200 `ResidentResponse` | `ResidentController.updateResident(Long id, ResidentUpdateRequest request)` | `ResidentResponse ResidentService.updateResident(Long id, ResidentUpdateRequest request)` | Quyền ghi hồ sơ cư dân theo D2 | 400, 401, 403, 404 | FE |
| Ghi tạm vắng hoặc quay về | `POST /api/residents/{residentId}/residency-events` | id cư dân + `ResidencyEventRequest` → 201 `ResidencyEventResponse` | `ResidentController.recordEvent(Long id, ResidencyEventRequest request)` | `ResidencyEventResponse ResidencyEventService.recordEvent(Long residentId, ResidencyEventRequest request)` | Đã mở cho MANAGER | 400 loại/ngày sai, 401, 403, 404, 409 nếu xung đột nghiệp vụ đã chốt | FE |
| Xem lịch sử biến động | `GET /api/residents/{residentId}/residency-events?page=0&size=20` | id cư dân + phân trang → 200 `PageResponse<ResidencyEventResponse>` | `ResidencyEventController.listEvents(Long residentId, Pageable pageable)` | `PageResponse<ResidencyEventResponse> ResidencyEventService.listEvents(Long residentId, Pageable pageable)` | Chưa mở, quyền đọc toàn bộ lịch sử chưa chốt | 400, 401, 403, 404 cư dân chưa có | FE, BE3 review nhu cầu tổng hợp |

Chữ ký query đề xuất dùng `@RequestParam(required = false)` cho `apartmentCode` và `@RequestParam` bắt buộc cho `apartmentId`. Các id từ path/query là số nguyên dương. Đề xuất trang bắt đầu từ 0, mặc định 20, giới hạn 100, căn hộ và cư dân xếp `id ASC`, biến động xếp `createdAt DESC, id DESC`. Kiểm tra query trước khi chuyển sang `Pageable` nếu cần trả 400 cho chỉ số âm hoặc kích thước ngoài giới hạn. Bỏ query `apartmentCode` để liệt kê toàn bộ. Nếu có mã, tìm khớp chính xác. Mã không khớp trả trang rỗng, căn tồn tại nhưng chưa có cư dân cũng trả trang rỗng.

Lát cắt danh sách căn khi D2 được duyệt sẽ đi từ `ApartmentController.listApartments` qua `ApartmentService.listApartments` tới `ApartmentRepository.findAll(Pageable)` hoặc `findByApartmentCode` cho bộ lọc chính xác. Với bộ lọc mã duy nhất, tổng là 0 hoặc 1 theo kết quả tìm. Trang ngoài phạm vi có `items: []`. Service ánh xạ sang `ApartmentResponse`. Quy tắc xác thực mặc định là nền kỹ thuật. Mục 11 ghi handler và quyền ACCOUNTANT sau quyết định D2.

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

`POST /api/auth/register` đã mở theo D1. JSON dưới đây là request và phản hồi 202 cho FE.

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

`GET /api/apartments?apartmentCode=1002&page=0&size=20` mở cho kế toán. Đây là JSON 200 cho fixture tích hợp.

~~~json
{"items":[{"id":42,"apartmentCode":"1002","areaM2":70.50}],"page":0,"size":20,"totalElements":1}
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

`POST /api/residents/73/residency-events` mở cho MANAGER. `expectedReturnDate` là ngày dự kiến. `endDate` trong response của đợt mới chỉ có ngày về thực tế sau khi ghi `QUAY_VE`. Xem mục 10 về lịch sử cũ.

~~~json
{"changeType":"TAM_VANG","startDate":"2026-11-10","expectedReturnDate":"2026-11-11","reason":"Ví dụ tạm vắng"}
~~~

~~~json
{"id":114,"residentId":73,"changeType":"TAM_VANG","startDate":"2026-11-10","endDate":null,"reason":"Ví dụ tạm vắng","createdAt":"2026-11-10T09:30:00","expectedReturnDate":"2026-11-11"}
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

4. Script chạy `contextLoads` theo mặc định, `AccountFlowTests` với `-AccountFlows`, `ApartmentResidentTests` với `-ResidenceFlows`, hoặc `AccountAccessTests` khi có `-ResidencyEvents` trên nhánh D1/D2. Khi lượt đầu đạt, script chạy toàn bộ suite rồi dừng instance test. Kết quả và log Maven nằm trong thư mục TEMP mà script in ra.

<details>
<summary>PowerShell để khởi tạo và kiểm thử</summary>

~~~powershell
param(
    [string]$Worktree = (Get-Location).Path,
    [string]$MysqlBin = 'C:\Program Files\MySQL\MySQL Server 8.4\bin',
    [string]$JdkHome = $env:JAVA_HOME,
    [switch]$AccountFlows,
    [switch]$ResidenceFlows,
    [switch]$ResidencyEvents,
    [switch]$IntegrationChecks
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
$freshDb = "${db}fresh"
if ($IntegrationChecks -and !$ResidencyEvents) { throw '-IntegrationChecks requires -ResidencyEvents.' }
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
    BE1_EVENT_TEST_DB = $env:BE1_EVENT_TEST_DB
    BE1_FRESH_TEST_DB = $env:BE1_FRESH_TEST_DB
    BE1_FRESH_TEST_URL = $env:BE1_FRESH_TEST_URL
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
    if ($AccountFlows -or $ResidenceFlows -or $ResidencyEvents) {
        $seed = [IO.File]::ReadAllText((Join-Path $worktree 'database/seed_data.sql'))
        if ([regex]::Matches($seed, $usePattern).Count -ne 1) { throw 'Unexpected database declarations in seed_data.sql.' }
        $testSeed = [regex]::Replace($seed, $usePattern, "USE $db;")
        if ($testSeed -match '(?i)\bbluemoon_db\b') { throw 'Unexpected reference to the original database in seed.' }

        $testSeed | & $mysql @client --user=root
        if ($LASTEXITCODE -ne 0) { throw 'Importing the isolated seed failed.' }
        $appSql += " GRANT UPDATE ON $db.users TO '$appUser'@'127.0.0.1';"
    }
    if ($ResidencyEvents) {
        $appSql += " GRANT INSERT ON $db.users TO '$appUser'@'127.0.0.1';"
        $migration = [IO.File]::ReadAllText((Join-Path $worktree 'database/migrations/001_residency_absences.sql'))
        $migration | & $mysql @client --user=root "--database=$db"
        if ($LASTEXITCODE -ne 0) { throw 'Applying the residency migration to the isolated database failed.' }
        $appSql += " GRANT INSERT, UPDATE ON $db.residency_logs TO '$appUser'@'127.0.0.1';"
        $appSql += " GRANT INSERT, UPDATE ON $db.residency_absences TO '$appUser'@'127.0.0.1';"
    }
    if ($ResidenceFlows -or $ResidencyEvents) {
        $appSql += " GRANT INSERT, UPDATE ON $db.apartments TO '$appUser'@'127.0.0.1';"
        $appSql += " GRANT INSERT, UPDATE ON $db.residents TO '$appUser'@'127.0.0.1';"
    }
    if ($IntegrationChecks) {
        $freshSchema = $testSchema.Replace("CREATE DATABASE $db", "CREATE DATABASE $freshDb").Replace("USE $db;", "USE $freshDb;")
        $null = & $mysql @client --user=root "--execute=$freshSchema"
        if ($LASTEXITCODE -ne 0) { throw 'Importing the fresh baseline schema failed.' }
        $migration | & $mysql @client --user=root "--database=$freshDb"
        if ($LASTEXITCODE -ne 0) { throw 'Migrating the fresh database failed.' }
        $appSql += " GRANT SELECT ON $freshDb.* TO '$appUser'@'127.0.0.1';"
        $appSql += " GRANT INSERT ON $freshDb.users TO '$appUser'@'127.0.0.1';"
        $appSql += " GRANT INSERT ON $freshDb.apartments TO '$appUser'@'127.0.0.1';"
    }
    $appResult = & $mysql @client --user=root "--execute=$appSql"
    if ($LASTEXITCODE -ne 0) { throw 'Creating the isolated test account failed.' }
    $appPassword = Read-GeneratedPassword $appResult $appUser

    $env:MYSQL_PWD = $appPassword
    $tableCount = & $mysql @client "--user=$appUser" "--database=$db" '--execute=SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE();'
    $expectedTables = if ($ResidencyEvents) { '10' } else { '9' }
    if ($LASTEXITCODE -ne 0 -or $tableCount -ne $expectedTables) { throw 'Unexpected isolated table count.' }
    $env:BE1_ACCOUNT_TEST_DB = if ($AccountFlows) { $db }
    $env:BE1_RESIDENCE_TEST_DB = if ($ResidenceFlows) { $db }
    $env:BE1_EVENT_TEST_DB = if ($ResidencyEvents) { $db }
    if ($AccountFlows -or $ResidenceFlows -or $ResidencyEvents) {
        $grants = & $mysql @client "--user=$appUser" "--database=$db" '--execute=SHOW GRANTS FOR CURRENT_USER;'
        if ($LASTEXITCODE -ne 0) { throw 'Reading isolated test grants failed.' }
        $grants | Write-Host
    }
    Write-Host "MySQL 8.4 at 127.0.0.1:$port, database $db, $expectedTables tables, account flows: $AccountFlows, residence flows: $ResidenceFlows, residency events: $ResidencyEvents. Logs: $testRoot"

    $env:MYSQL_PWD = $null
    $env:SPRING_DATASOURCE_URL = ('jdbc:mysql://127.0.0.1:{0}/{1}?useSSL=false&serverTimezone=Asia/Ho_Chi_Minh&allowPublicKeyRetrieval=true' -f $port, $db)
    $env:BE1_FRESH_TEST_DB = if ($IntegrationChecks) { $freshDb }
    $env:BE1_FRESH_TEST_URL = if ($IntegrationChecks) { $env:SPRING_DATASOURCE_URL.Replace("/$db"+'?', "/$freshDb"+'?') }
    $env:SPRING_DATASOURCE_USERNAME = $appUser
    $env:SPRING_DATASOURCE_PASSWORD = $appPassword
    $env:JAVA_HOME = $JdkHome
    Push-Location (Join-Path $worktree 'backend')
    try {
        if ($IntegrationChecks) {
            Invoke-MavenTest 'integration-http' @('-Dtest=AccountAccessTests')
        } elseif ($ResidencyEvents) {
            Invoke-MavenTest 'residency-events' @('-Dtest=AccountAccessTests')
        } elseif ($ResidenceFlows) {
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

Mốc bàn giao trước D1/D2. Mục 11 ghi trạng thái quyền và HTTP hiện hành.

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

Mốc bàn giao trước D1/D2. Mục 11 ghi trạng thái quyền và HTTP hiện hành.

**PR 3 phụ thuộc PR 2.** Base review tạm là `feat/be1-accounts` tại `406f6d8`. Head là `feat/be1-apartments-residents`. PR 3 dùng đăng nhập và filter chain thật từ PR 2 để kiểm tra các route đang đóng. Khi `develop` có PR 2 và các DTO cần dùng, đồng bộ nhánh rồi chuyển base review sang `develop`.

| Phạm vi | Đã có trong backend | HTTP hiện tại |
|---|---|---|
| Căn hộ | `ApartmentService` liệt kê, lọc chính xác theo mã, xem theo id, tạo và sửa các trường cơ bản. | `GET /api/apartments`, `GET /api/apartments/{id}`, `POST /api/apartments`, `PATCH /api/apartments/{id}` pending D2. |
| Cư dân | `ResidentService` liệt kê theo id căn, xem theo id, tạo hồ sơ tại căn đã tồn tại và sửa thông tin cơ bản. | `GET /api/residents`, `GET /api/residents/{id}`, `POST /api/residents`, `PATCH /api/residents/{id}` pending D2. |
| Biến động | Xem mục 10 về service lịch sử, tạm vắng và quay về. | Route ghi và đọc lịch sử pending D2. |

Chưa có ánh xạ quyền đọc hoặc ghi theo vai trò. `ApartmentController` và `ResidentController` chờ D2. Với tám route CRUD trên, filter trả 401 khi thiếu token và Spring MVC trả 404 khi có JWT hợp lệ vì chưa có handler. Sau khi D2 được ghi nhận, nối controller vào các service, kiểm tra account có quyền, account thiếu quyền và request thiếu token. Các mã 200/201/400/403/404/409 trong ma trận mục 3 mô tả hợp đồng mục tiêu.

### Ví dụ tích hợp cho FE, BE2 và BE3

Đề nghị FE và BE2 xác nhận fixture `id=42`, `apartmentCode="1002"`, tầng 10, diện tích `70.50` m². Mã là chuỗi. GET dự kiến dùng tham số `apartmentCode=1002`. Seed hiện tại có một bản ghi khác với mã `P1002`, id `3` và diện tích `90.00` m². Bộ lọc đối chiếu toàn mã theo collation MySQL và không thêm tiền tố. Dùng id từ response để tra cứu sau đó.

~~~json
{"items":[{"id":42,"apartmentCode":"1002","areaM2":70.50}],"page":0,"size":20,"totalElements":1}
~~~

BE2/BE3 trong cùng backend có thể inject `ApartmentService` và gọi `getSummary(apartmentId)`. `ApartmentSummary` có đúng `id`, `apartmentCode` và `areaM2`. Response cư dân dùng DTO riêng. `areaM2` dùng `BigDecimal` và cột `DECIMAL(8,2)`. Tóm tắt hiện trả dữ liệu hiện thời của căn. Việc chụp diện tích theo kỳ là một phần quyết định D4.

~~~json
{"id":42,"apartmentCode":"1002","areaM2":70.50}
~~~

Cả hai danh sách dùng thứ tự `id ASC`, trang đầu là 0, mặc định 20 và tối đa 100. Mã không khớp hoặc trang vượt phạm vi trả `items: []` với tổng tương ứng. Lọc cư dân theo căn đã có mà chưa có cư dân trả trang rỗng. Id căn không tồn tại phát sinh lỗi 404 ở lớp service.

### Toàn vẹn dữ liệu và quyết định mở

- Tái dùng ràng buộc MySQL `UNIQUE` của mã căn và CCCD, cùng khóa ngoại `residents.apartment_id`. Khi nối HTTP, lỗi ràng buộc unique trả 409 qua bộ xử lý lỗi hiện có. Cột CCCD là `VARCHAR(20) UNIQUE` cho phép nhiều `NULL`. DTO ghi giữ CCCD dạng chuỗi để bảo toàn số 0 đầu, bỏ qua CCCD vắng hoặc `null` khi PATCH, và từ chối chuỗi trắng. Response cư dân và bản tóm tắt căn không có CCCD. D2 vẫn cần chốt quyền thao tác với dữ liệu này trước khi mở route.
- Schema được giữ nguyên. Khi tạo bản ghi, các cột ngoài DTO dùng mặc định hiện có của schema. PATCH căn hoặc cư dân không cập nhật trạng thái cư trú hay sử dụng căn. Không có thao tác xóa trong phạm vi này. Schema hiện có các khóa ngoại xóa dây chuyền, nên mọi đề xuất xóa sau này cần bảo toàn nhật ký cư trú và dữ liệu thu phí.
- **D3** đã có quy tắc tạm vắng/quay về BE1 xác nhận ở mục 10. Danh sách cư dân mục 9 vẫn lọc theo liên kết `apartment_id`. Chính sách chuyển căn, chuyển đi và khai tử cần quyết định riêng.
- **D4** cần chốt căn trống có thuộc phạm vi từng khoản thu và kỳ thu hay không, cùng thời điểm chụp dữ liệu. Service không suy ra trạng thái căn từ số người hiện diện và không đưa quyết định thu phí vào `ApartmentSummary`.

### Kiểm thử với MySQL riêng

Lấy script trong mục 6, chạy tại thư mục gốc của nhánh với `-AccountFlows -ResidenceFlows`. Fixture cư trú tạo căn 42 trong giao dịch test rồi rollback. Script nạp seed hiện có, cấp `SELECT` trên database test, `UPDATE` trên `users` cho fixture JWT, và `INSERT, UPDATE` trên `apartments` cùng `residents`. Cấu hình này không cần quyền `DELETE`.

| Lệnh đã chạy từ `backend` ngày 08/12/2026 | Kết quả |
|---|---|
| `.\mvnw.cmd --batch-mode --no-transfer-progress clean '-Dtest=ApartmentResidentTests' test` | **10/10 đạt**. Kiểm tra tìm mã, phân trang, tóm tắt, ghi dữ liệu, diện tích sai, mã căn/CCCD trùng, căn không tồn tại, khóa ngoại MySQL và tám route pending qua filter chain thật. |
| `.\mvnw.cmd --batch-mode --no-transfer-progress clean test` | **25/25 đạt** trên MySQL 8.4.13. Không có test lỗi hoặc bị bỏ qua. Instance test đã dừng. |

## 10. Prompt 4 | Lịch sử cư trú, tạm vắng và quay về

Mốc bàn giao trước D1/D2. Mục 11 ghi trạng thái quyền và HTTP hiện hành.

**PR 4 phụ thuộc PR 3.** Base review tạm là `feat/be1-apartments-residents` tại `d617eaa`. Head là `feat/be1-residency-events`. Đổi base review sang `develop` sau khi PR 3 đã merge và PR 4 được đồng bộ.

**D3 — BE1 xác nhận quy tắc tạm vắng/quay về.** Cư dân giữ nguyên liên kết căn và loại cư trú. Khoảng vắng tính từ ngày đi đến hết ngày trước ngày thực tế quay về. Ngày dự kiến chỉ để tham khảo. Quay về cùng ngày tạo khoảng vắng rỗng.

| Chức năng | Hợp đồng service |
|---|---|
| Lịch sử theo `residentId` | `ResidencyEventService.listEvents` dùng trang từ 0, mặc định 20, tối đa 100, sắp `createdAt DESC, id DESC`. Cư dân không tồn tại phát sinh 404. Cư dân chưa có lịch sử nhận trang rỗng. |
| Ghi tạm vắng hoặc quay về | `recordEvent` nhận `TAM_VANG` với ngày đi ở `startDate` và `expectedReturnDate` tùy chọn. Với `QUAY_VE`, `startDate` là ngày về thực tế. Ngày dự kiến hoặc ngày thực tế trước ngày đi phát sinh 400. Đợt vắng chồng lấn hoặc quay về khi không có đợt đang mở phát sinh 409. |
| Hiện diện theo ngày | BE3 gọi trực tiếp `getPresence(apartmentId, date)`. Kết quả gồm số thuộc căn, có mặt và tạm vắng. Service dùng các liên kết căn hiện tại, trừ bản ghi có trạng thái `DA_CHUYEN_DI` đã có. Truy vấn hồi tố riêng phần vắng mặt trong tập cư dân đó. |
| HTTP | Theo mục 11, POST đã mở cho MANAGER. GET lịch sử đầy đủ chưa mở. Hiện diện theo ngày là service nội bộ. |

### Schema và giao dịch

Schema gốc dùng `residents.residency_status` cho cả loại cư trú và trạng thái legacy `TAM_VANG`. Log chỉ có `end_date` chưa phân biệt ngày dự kiến và ngày về thực tế, và thiếu loại `QUAY_VE`. [Migration 001](../../database/migrations/001_residency_absences.sql) bổ sung loại sự kiện đó, chỉ mục lịch sử và bảng `residency_absences` liên kết hai log qua khóa ngoại. Bảng mới lưu ngày dự kiến riêng. Ngày thực tế lấy từ log quay về. Chạy migration một lần bằng tài khoản nâng cấp schema trên database được chọn. Database mới nạp `schema.sql` trước. Hibernate giữ `ddl-auto=none`.

Mỗi lần ghi khóa hàng cư dân, lưu log và cập nhật đợt vắng trong cùng transaction. Đợt đóng khi đã liên kết log quay về. Trạng thái tại ngày truy vấn được tính từ khoảng vắng đã lưu. `apartment_id` và loại cư trú được giữ nguyên. History giữ `end_date` cũ và đánh dấu `legacyAbsence: true` với log vắng chưa liên kết. FE chỉ đọc `endDate` của đợt vắng mới là ngày thực tế. Service báo xung đột khi dữ liệu vắng cũ chưa xác minh làm kết quả hiện diện không chắc chắn. Cần xác minh loại cư trú và mốc quay về trước khi chuyển đổi dữ liệu cũ.

### Ví dụ căn 1002 cho FE và BE3

Fixture dùng căn `id=42`, mã `1002` và hai cư dân. Một người đi ngày 10/11/2026, dự kiến về ngày 11 và thực tế về ngày 15.

| Ngày | Thuộc căn | Có mặt | Tạm vắng |
|---|---:|---:|---:|
| 09/11 | 2 | 2 | 0 |
| 10/11 | 2 | 1 | 1 |
| 12/11 | 2 | 1 | 1 |
| 15/11 | 2 | 2 | 0 |

Sau khi ghi ngày thực tế quay về, truy vấn lại ngày 12 vẫn trả `(2, 1, 1)`. Hai kết quả để FE và BE3 đối chiếu:

~~~json
{"apartmentId":42,"date":"2026-11-12","members":2,"present":1,"absent":1}
{"apartmentId":42,"date":"2026-11-15","members":2,"present":2,"absent":0}
~~~

Body quay về dành cho MANAGER:

~~~json
{"changeType":"QUAY_VE","startDate":"2026-11-15"}
~~~

Chuyển căn, chuyển đi, khai tử, lịch sử liên kết căn và chính sách thu phí căn trống vẫn là các quyết định riêng.

### Kiểm thử MySQL biệt lập

Lấy script mục 6 và dùng `-AccountFlows -ResidenceFlows -ResidencyEvents`. Script nạp schema và seed gốc, áp dụng migration vào database test bằng tài khoản thiết lập, rồi chạy riêng ca cư trú và toàn suite. Quyền ghi chỉ cấp cho các bảng test cần dùng. Fixture rollback sau các ca ghi.

| Lệnh chạy từ `backend` ngày 08/12/2026 | Kết quả |
|---|---|
| `.\mvnw.cmd --batch-mode --no-transfer-progress clean '-Dtest=AccountAccessTests' test` | **7/7 đạt**. Bao phủ căn 1002, dự kiến khác ngày thực tế, lịch sử rỗng/không tồn tại, thứ tự khi trùng thời điểm, quay về khi chưa có đợt mở, ngày sai/chồng lấn, dữ liệu cũ và rollback sau khi log cùng liên kết trạng thái đã ghi vào MySQL. |
| `.\mvnw.cmd --batch-mode --no-transfer-progress clean test` | **32/32 đạt**, không lỗi và không bỏ qua ca nào. MySQL 8.4.13 test đã dừng. |

## 11. D1/D2 | BE1 đã xác nhận ngày 08/12/2026

Tài liệu này là bàn giao chung cho FE, BE2 và BE3. Nhánh `feat/be1-d1-d2` dựa trên `feat/be1-residency-events` ở `56e8eef`, mốc cũ đạt 32/32 test. Phần dưới ghi quyền đã chốt và trạng thái API của nhánh này.

| Vai trò đã chốt | Quyền | API trên nhánh |
|---|---|---|
| Kế toán → `ACCOUNTANT` | Xem danh sách căn để chọn căn thu phí. Mỗi bản ghi gồm đúng `id`, `apartmentCode`, `areaM2`. | `GET /api/apartments?apartmentCode=1002&page=0&size=20` → 200. Mã tùy chọn, trang từ 0, mặc định 20, tối đa 100. Phân trang nằm ngoài bản ghi căn. |
| Cán bộ cư trú → `MANAGER` | Xem, sửa hồ sơ cư dân và ghi biến động đã hỗ trợ. | `GET /api/residents?apartmentId=42`, `GET /api/residents/{id}`, `PATCH /api/residents/{id}` → 200. PATCH sửa tên/ngày sinh. `POST /api/residents/{id}/residency-events` → 201 cho tạm vắng/quay về. Response cư dân không có CCCD. |
| Quản trị tài khoản → `ADMIN` | Xem hàng chờ, duyệt, gán vai trò, kích hoạt và khóa. | `GET /api/admin/users/pending?page=0&size=20` → 200 với `id`, `username`, `fullName` trong từng mục. `POST /api/admin/users/{id}/approval` nhận `{"role":"ACCOUNTANT"}` → 204. `POST /api/admin/users/{id}/lock` → 204. |

Thiếu xác thực nhận 401, JWT đúng nhưng sai vai trò nhận 403. Kế toán và quản trị tài khoản không có quyền cư trú từ vai trò đó. Các quyền hồ sơ cá nhân và đổi mật khẩu tiếp tục dành cho người đăng nhập. Quyền tạo/sửa căn, tạo cư dân, đọc đầy đủ CCCD, đọc toàn bộ lịch sử và kiêm nhiệm vẫn chờ. API chi tiết căn riêng và API mở khóa độc lập chưa được mở. GET lịch sử đầy đủ trả 405 trên đường dẫn chỉ hỗ trợ POST. Quy tắc thu phí căn trống vẫn thuộc D4.

### Đăng ký và kích hoạt

`POST /api/auth/register` mở ẩn danh, nhận `username`, `password`, `fullName` và trả 202 với `{"username":"..." }`. Input ngoài hợp đồng như `role` và `isActive` không cấp quyền. Backend lưu hash BCrypt, `role=NULL` và `is_active=FALSE`. Username trùng trả 409, input sai trả 400. FE hiển thị “Tài khoản đang chờ quản trị viên duyệt” và chuyển vào nghiệp vụ sau khi đăng nhập thành công.

Quản trị chọn tài khoản từ hàng chờ và gửi một vai trò hợp lệ `ADMIN`, `MANAGER` hoặc `ACCOUNTANT`. Duyệt gán vai trò và kích hoạt cùng giao dịch. Khóa giữ vai trò, tắt hoạt động và làm JWT cũ bị từ chối từ request kế tiếp. Duyệt/khóa sai trạng thái trả 409, id không tồn tại trả 404. Bản ghi cũ đã có vai trò và `is_active=FALSE` không tự chuyển sang hàng chờ. Xem mục 8 về hiệu lực JWT sau đổi mật khẩu hoặc khi trạng thái được bật lại.

Môi trường dev mới chạy một tiến trình thiết lập với profile `dev-bootstrap`, cung cấp `BLUEMOON_DEV_ADMIN_USERNAME` và `BLUEMOON_DEV_ADMIN_PASSWORD` qua biến môi trường của tiến trình. Profile tạo quản trị viên đầu tiên nếu DB chưa có vai trò `ADMIN`, dùng BCrypt và không ghi đè tài khoản hiện có. Dừng tiến trình thiết lập và bỏ profile cùng hai biến khi chạy bình thường. Với DB dev đã nạp seed có ADMIN mẫu, provision mật khẩu riêng cho bản ghi đó qua quản trị DB dev hoặc dùng DB mới chưa nạp seed để chạy bootstrap. Không dùng profile này khi triển khai thực tế.

### Bàn giao FE, BE2, BE3

Phần tử danh sách cho fixture căn 1002 là `{"id":42,"apartmentCode":"1002","areaM2":70.50}`. BE2 dùng id ổn định, mã hiển thị và diện tích m². Trong cùng backend, dùng `ApartmentService.getSummary(id)`. BE3 dùng mốc ngày 12 là `(2, 1, 1)` và ngày 15 là `(2, 2, 0)`, theo thứ tự thuộc căn, có mặt, tạm vắng. Ngày dự kiến không kết thúc đợt vắng. Tham chiếu mục 10 về migration và dữ liệu cũ.

### Nghiệm thu HTTP trên MySQL 8.4.13 biệt lập

- `AccountAccessTests` đạt **3/3** qua filter chain thật. Căn `1002` có id 42 và đúng ba trường. Kế toán bị từ chối khi đọc/sửa cư dân hoặc duyệt tài khoản. MANAGER đọc, sửa hồ sơ cơ bản và ghi đi/về qua HTTP.
- Đã kiểm tra đăng ký trùng, đăng nhập khi chờ duyệt, duyệt/kích hoạt đúng vai trò, và JWT bị từ chối ngay sau khi khóa. Toàn suite đạt **35/35**, không lỗi và không bỏ qua ca nào.
- Chạy script mục 6 với `-AccountFlows -ResidenceFlows -ResidencyEvents`. Ca tập trung là `AccountAccessTests`, sau đó chạy lại toàn suite với migration đã áp dụng trên database riêng.

Commit triển khai đã kiểm thử: 074f576.

## 12. Prompt 5 | Nghiệm thu luồng 1–2

### Commit, base review và PR

Head đầu vào `be7632a` trên `feat/be1-d1-d2`, với phần API tại `074f576`. Tại thời điểm kiểm tra ngày 08/12/2026, GitHub REST API trả 0 PR của repository ở mọi trạng thái và `git ls-remote` chỉ thấy `develop` ở `9b4c912` trong các ref đã kiểm tra. Chưa có số PR hoặc base PR từ xa. Base review dự kiến của `test/be1-integration` là `feat/be1-d1-d2` để chỉ hiện thay đổi nghiệm thu. Nhánh D1/D2 lấy `56e8eef` của `feat/be1-residency-events`. Các quan hệ phụ thuộc trước đó ghi ở mục 8–11.

### Đối chiếu ma trận với route thật

`SecurityConfig` mở ẩn danh đúng hai thao tác POST dưới đây. Các route còn lại yêu cầu JWT, và controller nghiệp vụ áp dụng quyền theo vai trò. Thiếu token trên route bảo vệ trả 401. Với request hợp lệ đã xác thực nhưng sai quyền, các route có phân vai trả 403.

| HTTP | Quyền và hợp đồng thực tế | Ca kiểm chứng |
|---|---|---|
| POST `/api/auth/register` | Ẩn danh, 202 với `username`. Backend ghi chờ duyệt, bỏ qua vai trò và trạng thái do client gửi. 400 input sai, 409 username trùng. | `AccountAccessTests`. |
| POST `/api/auth/login` | Ẩn danh, 200 với `token`, 400 lỗi đầu vào, 401 khi sai thông tin, chờ duyệt hoặc bị khóa. | `AccountFlowTests`, `AccountAccessTests`, `FreshDatabaseIntegrationTests`. |
| GET/PATCH `/api/auth/me` | JWT chính chủ, 200 với `id`, `username`, `fullName`, `email`, `phone`. PATCH nhận ba trường thông tin liên hệ trong DTO, 400 dữ liệu sai, 409 email trùng. 404 nếu hồ sơ biến mất trước khi service đọc. | `AccountFlowTests`. |
| POST `/api/auth/me/change-password` | JWT chính chủ và mật khẩu hiện tại. 204 body rỗng, 400 lỗi DTO hoặc vượt giới hạn BCrypt, 401 khi mật khẩu hiện tại sai, 404 nếu hồ sơ biến mất. | `AccountFlowTests`. |
| GET `/api/admin/users/pending` | ADMIN, 200. Trang chứa `id`, `username`, `fullName` của từng tài khoản. 400 khi tham số trang không hợp lệ. | `AccountAccessTests`, `FreshDatabaseIntegrationTests`. |
| POST `/api/admin/users/{id}/approval`, POST `/api/admin/users/{id}/lock` | ADMIN, 204. Duyệt nhận `role` thuộc enum duy nhất và kích hoạt trong cùng giao dịch. Khóa giữ vai trò và từ chối JWT cũ ở request kế tiếp. 400 đầu vào sai, 404 không có tài khoản, 409 sai trạng thái. | `AccountAccessTests`. |
| GET `/api/apartments` | ACCOUNTANT, 200 với projection ba trường và metadata phân trang. Lọc theo toàn mã, 400 tham số không hợp lệ. | `AccountAccessTests`, `FreshDatabaseIntegrationTests`. |
| GET `/api/residents?apartmentId={id}`, GET `/api/residents/{id}` | MANAGER, 200 với DTO cư dân cơ bản gồm `id`, `apartmentId`, `fullName`, `dateOfBirth`. 400 tham số sai, 404 thiếu căn/cư dân. | `AccountAccessTests`. |
| PATCH `/api/residents/{id}` | MANAGER, 200. Nhận tên và ngày sinh, 400 cho dữ liệu không hợp lệ hoặc gửi CCCD, 404 thiếu hồ sơ. | `AccountAccessTests`. |
| POST `/api/residents/{id}/residency-events` | MANAGER, 201 với log tạm vắng/quay về. 400 loại hoặc ngày sai, 404 thiếu cư dân, 409 xung đột như quay về lần nữa. | `AccountAccessTests`, `ResidencyEventTests`. |

Quyền tạo/sửa căn, xem chi tiết căn riêng qua HTTP, tạo cư dân, đọc đầy đủ CCCD, đọc toàn bộ lịch sử và kiêm nhiệm vẫn chờ. POST tạo căn và tạo cư dân trả 405 cho request đã xác thực vì path chỉ mở GET tương ứng. GET toàn bộ lịch sử trả 405 trên path đã có POST biến động. Chuyển căn, chuyển đi, khai tử và quy tắc thu phí căn trống còn mở.

### Payload và tầng nghiệm thu

Đã kiểm thử HTTP, chờ FE tích hợp. Request TCP loopback `GET /api/apartments?apartmentCode=1002&page=0&size=20` với JWT kế toán trả 200 và đúng ba khóa mỗi bản ghi.

~~~json
{"items":[{"id":42,"apartmentCode":"1002","areaM2":70.50}],"page":0,"size":20,"totalElements":1}
~~~

BE2 dùng cùng projection `ApartmentSummary`, có thể gọi `ApartmentService.getSummary(id)` trong backend. BE3 xem số thuộc căn, có mặt và tạm vắng theo đúng thứ tự trong bảng mục 10. Kịch bản tích hợp đăng nhập bằng HTTP, tạo căn và hai cư dân bằng service, đọc/sửa cư dân bằng HTTP, ghi đi ngày 10 và quay về ngày 15 bằng HTTP. Sau đó `ResidencyEventService` đọc lịch sử theo thứ tự quay về rồi tạm vắng và kiểm chứng lại ngày 12 là `(2, 1, 1)`, ngày 15 là `(2, 2, 0)`. Ngày dự kiến về là 11 và không làm giảm thời gian vắng. Đây là kết quả service cho lịch sử và tổng hợp. FE chưa nối vào luồng nghiệm thu.

### Nâng cấp, bootstrap và nhận diện dữ liệu cũ

Đã thử hai đường nâng cấp trên MySQL test. DB trống được nạp `schema.sql`, sau đó áp dụng `001_residency_absences.sql` rồi khởi động backend với profile `dev-bootstrap`. Test sinh mật khẩu trong tiến trình, dùng cùng hai khóa cấu hình mô tả ở mục 11 và đăng nhập qua HTTP vào tài khoản ADMIN vừa tạo. DB phiên bản trước được nạp schema và seed trước migration. Test giữ nguyên log tạm vắng cũ của cư dân seed và xác nhận service báo xung đột khi cố tổng hợp hiện diện từ dữ liệu chưa xác minh.

Chạy migration một lần bằng tài khoản nâng cấp schema trên DB đích trước khi bật chức năng cư trú. Migration giữ `end_date` gốc và thêm `QUAY_VE`, index lịch sử cùng bảng liên kết. Khi rà soát dữ liệu, log `TAM_VANG` không có dòng `residency_absences` là đợt legacy chưa được đối soát. Dòng liên kết có `return_log_id IS NULL` là đợt đang mở trong mô hình mới. Chỉ `start_date` của log quay về được liên kết xác nhận ngày thực tế. Có thể tìm hai nhóm bằng truy vấn chỉ đọc:

~~~sql
SELECT l.id, l.resident_id, l.start_date, l.end_date,
       CASE WHEN a.departure_log_id IS NULL THEN 'LEGACY_UNVERIFIED'
            ELSE 'OPEN_CONFIRMED_DEPARTURE' END AS review_status
FROM residency_logs l
LEFT JOIN residency_absences a ON a.departure_log_id = l.id
WHERE l.change_type = 'TAM_VANG' AND a.return_log_id IS NULL
ORDER BY l.resident_id, l.start_date, l.id;
~~~

Rà soát thêm cư dân có `residency_status='TAM_VANG'` và không có log. Xác minh loại cư trú và ngày về thực tế trước khi chuyển đổi. Không dùng `end_date` cũ làm bằng chứng đã quay về.

### Nội dung PR đề xuất

**Tiêu đề** `test(be1): verify approved account and residence flows`

**Mục tiêu và phạm vi** Nghiệm thu các API đã mở theo D1/D2, nối ca HTTP ghi biến động với kết quả đọc ở tầng service, kiểm tra bootstrap admin và hai đường nâng cấp migration. Thay đổi chỉ ở test và tài liệu bàn giao. Base review cục bộ đề xuất là `feat/be1-d1-d2`.

**Cách kiểm tra** Sao chép script mục 6 rồi chạy với `-AccountFlows -ResidenceFlows -ResidencyEvents -IntegrationChecks`. Script chạy Maven Wrapper trên DB có seed cũ và DB không seed, cả hai được áp dụng migration trên instance riêng. Mục kết quả bên dưới ghi các lượt đã chạy.

**Ảnh hưởng** FE dùng payload ba trường đã đối chiếu qua HTTP và còn cần nối giao diện. BE2 tiếp tục dùng tóm tắt căn ba trường và quyết định D4 theo kỳ. BE3 dùng kết quả hiện diện theo ngày, kiểm tra dữ liệu legacy trước khi đưa vào tổng hợp. BE1 giữ route chưa được duyệt ở trạng thái chờ.

**Revert** Revert commit nghiệm thu để bỏ phần test và hướng dẫn của PR này. PR không thêm thay đổi schema hay runtime mới. Nếu rollback phần ứng dụng ở chuỗi PR trước, giữ migration đã áp dụng và dữ liệu cư trú đã ghi. Không xóa bảng liên kết hoặc loại `QUAY_VE` như một phần revert PR nghiệm thu.

### Kết quả thực chạy ngày 08/12/2026

- `.\mvnw.cmd --batch-mode --no-transfer-progress clean '-Dtest=AccountAccessTests' test` đạt **3/3** trên DB nâng cấp từ schema và seed trước migration.
- `.\mvnw.cmd --batch-mode --no-transfer-progress clean test` đạt **36/36**, không lỗi và không bỏ qua ca nào. Gồm test khởi động DB mới, profile bootstrap và HTTP qua TCP loopback. Cả hai lượt dùng JDK 25.0.3 biên dịch theo release 21, MySQL 8.4.13 biệt lập đã dừng.
- Không chạy E2E trên FE. Đã test HTTP, chờ tích hợp FE. Các thao tác chưa được duyệt giữ nguyên trạng thái chờ trong ma trận. Kết quả không xác nhận toàn bộ nghiệp vụ luồng 1–2 đã hoàn tất.
