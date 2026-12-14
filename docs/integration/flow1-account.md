# Luồng 1 | Tài khoản và quyền truy cập

Chỉ hai thao tác `POST /api/auth/login` và `POST /api/auth/register` cho phép gọi ẩn danh. Gửi `Authorization: Bearer <token>` trên các route bảo vệ. Thiếu JWT hợp lệ hoặc dùng token của tài khoản đã khóa trả `401`. Tài khoản đã xác thực nhưng thiếu quyền trả `403`.

| Endpoint | Quyền và dữ liệu vào | Kết quả |
| --- | --- | --- |
| `POST /api/auth/register` | Công khai. `username`, `password`, `fullName` | `202` với `{ "username": "..." }`. Tài khoản chờ duyệt có `role=NULL`, `is_active=false`. Backend quyết định vai trò và trạng thái. `400` dữ liệu sai, `409` tên đăng nhập trùng. |
| `POST /api/auth/login` | Công khai. `username`, `password` | `200` với `{ "token": "..." }`. Sai thông tin, chờ duyệt và đã khóa cùng trả `401`. `400` khi dữ liệu đầu vào sai. |
| `GET /api/auth/me` | JWT chính chủ | `200` với đúng `id`, `username`, `fullName`, `email`, `phone`, `role` (`ADMIN` / `MANAGER` / `ACCOUNTANT`, chỉ để hiển thị; quyền vẫn do backend kiểm tra). |
| `PATCH /api/auth/me` | JWT chính chủ. `fullName`, `email`, `phone` tùy chọn (không đổi được `role`) | `200` với cùng DTO. Trường vắng hoặc `null` giữ giá trị cũ. `400` dữ liệu sai, `409` email trùng. |
| `POST /api/auth/me/change-password` | JWT chính chủ. `currentPassword`, `newPassword` | `204` khi lưu hash BCrypt thành công. `400` nếu dữ liệu hoặc mật khẩu mới sai giới hạn, `401` nếu mật khẩu hiện tại sai. |
| `GET /api/admin/users/pending` | `ADMIN`. `page`, `size` tùy chọn | `200` với `items`, `page`, `size`, `totalElements`. Mỗi tài khoản có `id`, `username`, `fullName`. Trang bắt đầu từ 0, mặc định 20 và tối đa 100 phần tử. Hàng chờ chỉ gồm hồ sơ chưa có vai trò và chưa kích hoạt. |
| `POST /api/admin/users/{id}/approval` | `ADMIN`. `{ "role": "MANAGER" }` hoặc `ACCOUNTANT` / `ADMIN` | `204` sau khi gán vai trò và kích hoạt trong cùng giao dịch. `400` dữ liệu sai, `404` thiếu hồ sơ, `409` sai trạng thái. |
| `POST /api/admin/users/{id}/lock` | `ADMIN`. Body rỗng | `204` sau khi tắt hoạt động và giữ vai trò. `404` thiếu hồ sơ, `409` sai trạng thái. |

Mật khẩu đăng ký và mật khẩu mới dùng tối đa 72 byte UTF-8. Backend kiểm tra trạng thái tài khoản trong MySQL ở mỗi request có Bearer JWT. Sau khóa, JWT đã cấp nhận `401` từ request kế tiếp. Đổi mật khẩu cập nhật hash. JWT đã cấp vẫn dùng được đến khi hết hạn nếu tài khoản còn hoạt động. Payload hồ sơ giữ sáu trường nêu trên. Quyền thao tác do BE kiểm tra theo vai trò, gồm quyền cư trú trong [hợp đồng luồng 2](flow2-residency.md).

## Bootstrap quản trị viên trên DB phát triển mới

1. Tạo database trống từ [schema hiện hành](../../database/bluemoon_schema.sql). Dùng tài khoản MySQL ứng dụng riêng cho database đó. Giữ bảng `users` trống cho kịch bản bootstrap.
2. Cấp `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` và `JWT_SECRET` cho tiến trình. `DB_PASSWORD` là tên hỗ trợ cho mật khẩu khi dùng cấu hình datasource mặc định của repo. Cấp `JWT_SECRET` dưới dạng Base64 của khóa ngẫu nhiên dài ít nhất 32 byte và dùng cùng giá trị cho các tiến trình backend phục vụ cùng phiên.
3. Đặt `SPRING_PROFILES_ACTIVE=dev-bootstrap`, `BLUEMOON_DEV_ADMIN_USERNAME` và `BLUEMOON_DEV_ADMIN_PASSWORD` trong môi trường của tiến trình thiết lập rồi chạy lệnh dưới đây từ `backend`. Khi chưa có tài khoản mang vai trò `ADMIN`, profile tạo một quản trị viên hoạt động. Nếu DB đã có `ADMIN`, profile giữ các tài khoản hiện có.
4. Đăng nhập qua `POST /api/auth/login`, kiểm tra `GET /api/admin/users/pending`, rồi dừng tiến trình thiết lập. Khi chạy bình thường, bỏ profile `dev-bootstrap` và hai biến bootstrap. Với DB mẫu đã nạp seed, cấp mật khẩu riêng cho tài khoản mẫu trên DB phát triển nếu cần đăng nhập. File seed chứa hash mẫu.

Trong terminal phát triển đã cấp cấu hình MySQL và JWT, dùng tên quản trị viên minh họa dưới đây hoặc chọn tên riêng. [Cấu hình tiến trình backend](../../README.md#bước-2-chạy-backend-spring-boot)

~~~powershell
$env:SPRING_PROFILES_ACTIVE = 'dev-bootstrap'
$env:BLUEMOON_DEV_ADMIN_USERNAME = 'bluemoon_admin_example'
$env:BLUEMOON_DEV_ADMIN_PASSWORD = Read-Host 'Mật khẩu ADMIN cục bộ' -MaskInput
.\mvnw.cmd --batch-mode --no-transfer-progress spring-boot:run
~~~

Trong terminal khác, nhập lại mật khẩu đã đặt và kiểm tra quyền ADMIN. Đổi URL nếu đã đặt cổng khác.

~~~powershell
$login = @{
    username = 'bluemoon_admin_example'
    password = Read-Host 'Mật khẩu ADMIN cục bộ' -MaskInput
} | ConvertTo-Json -Compress
$auth = Invoke-RestMethod 'http://localhost:8080/api/auth/login' -Method Post -ContentType 'application/json' -Body $login
$queue = Invoke-WebRequest 'http://localhost:8080/api/admin/users/pending' -Headers @{ Authorization = "Bearer $($auth.token)" }
$queue.StatusCode
~~~

`FreshDatabaseIntegrationTests` dùng đúng profile và hai khóa bootstrap, sau đó đăng ký, duyệt, đăng nhập, thao tác cư trú và xác minh JWT cũ sau khóa qua HTTP loopback. `AccountAccessTests` và `AccountFlowTests` kiểm tra quyền, xác thực, cập nhật hồ sơ và đổi mật khẩu. [Thiết lập DB test](flow2-residency.md#chạy-kiểm-thử).
