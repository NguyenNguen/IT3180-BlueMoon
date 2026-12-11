# Hệ thống Quản lý Thu phí Chung cư BlueMoon (IT3180)

Ứng dụng web hỗ trợ Ban quản trị chung cư BlueMoon quản lý căn hộ, nhân khẩu, các khoản phí bắt buộc/tự nguyện (v1.0) và phí gửi xe, thu hộ điện nước internet (v2.0).

## 1. Công nghệ sử dụng
* **Backend:** Java 21, Spring Boot 4.2.0 (Web, Data JPA, Security + JWT, Validation), Maven Wrapper (Maven 3.10.2)
* **Frontend:** ReactJS (Vite), React Router, Axios, Ant Design
* **Database:** MySQL Server 8.0+

## 2. Yêu cầu môi trường
* JDK 21 trở lên (`java -version`, `JAVA_HOME`). POM biên dịch theo Java 21.
* Node.js 18 trở lên (`node -v`)
* MySQL Server 8.0+ với CLI `mysql`. Có thể dùng MySQL Workbench. Các kịch bản nghiệm thu dùng MySQL 8.4.
* IDE khuyến nghị: IntelliJ IDEA (Backend) / VS Code (Frontend)

## 3. Cấu trúc thư mục
```text
bluemoon-fee-management/
├── backend/       # Mã nguồn Java Spring Boot (cổng 8080)
├── frontend/      # Mã nguồn ReactJS + Vite (cổng 5173)
├── database/      # File schema.sql và seed_data.sql (MySQL)
└── docs/          # Biểu đồ UML, mockup và báo cáo IT3180
```

## 4. Hướng dẫn cài đặt và chạy dự án

> **Thành viên chạy thử trên Windows:** xem [hướng dẫn từng bước](docs/huong-dan-chay-local.md) — gồm tạo DB, biến môi trường, file `frontend/.env.local`, mật khẩu tài khoản mẫu, cập nhật code từ `develop` và các lỗi thường gặp.

### Bước 1: Khởi tạo cơ sở dữ liệu (MySQL)
1. Với DB mới, dùng CLI `mysql -u <tài-khoản-DDL> -p` rồi chạy `source database/schema.sql` từ thư mục gốc. Schema đã có DDL cư trú 001/002 và cột phân loại phí gửi xe 004.
2. Với DB mẫu mới, chạy tiếp `source database/seed_data.sql` đúng một lần. Seed có sẵn các kỳ thuộc căn và phân loại phí gửi xe. Với DB trống, tạo ADMIN theo [hướng dẫn bootstrap](docs/integration/account-flow.md#bootstrap-quản-trị-viên-trên-db-phát-triển-mới).
3. Với bản sao DB hiện hữu, dùng preflight để xác định DDL còn thiếu, bổ sung dữ liệu có căn cứ và đối soát trước khi nâng cấp môi trường dùng chung. Xem [nâng cấp cư trú](docs/integration/residency-flow.md#nâng-cấp-db-hiện-hữu) và [nâng cấp phân loại phí gửi xe](docs/integration/flow5-vehicles-utilities.md#từ-đăng-ký-xe-đến-công-nợ-gửi-xe).

### Bước 2: Chạy Backend (Spring Boot)
Cấp cấu hình MySQL và JWT cho tiến trình bằng biến môi trường. Ví dụ PowerShell 7 cho máy phát triển, với tên tài khoản minh họa và mật khẩu nhập tại chỗ:

```powershell
$env:SPRING_DATASOURCE_URL = 'jdbc:mysql://127.0.0.1:3306/bluemoon_db?useSSL=false&serverTimezone=Asia/Ho_Chi_Minh&allowPublicKeyRetrieval=true'
$env:SPRING_DATASOURCE_USERNAME = 'bluemoon_app_example'
$env:SPRING_DATASOURCE_PASSWORD = Read-Host 'Mật khẩu MySQL cục bộ' -MaskInput
$env:JWT_SECRET = [Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
Set-Location backend
.\mvnw.cmd --batch-mode --no-transfer-progress spring-boot:run
```

Trên Linux/macOS, dùng `./mvnw`. Có thể build bằng `-DskipTests package` rồi chạy `java -jar target/backend-0.0.1-SNAPSHOT.jar`. Backend mặc định ở cổng 8080, có thể đặt `SERVER_PORT`. Nếu chạy từ IDE, import `backend/pom.xml` và cấp cùng các biến cho cấu hình chạy `BackendApplication`.

| Biến | Cấu hình BE |
| --- | --- |
| `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` | Nên chỉ định URL và tài khoản MySQL riêng của ứng dụng. Mặc định trỏ tới `localhost:3306/bluemoon_db` với tên người dùng `root`. Hibernate dùng `ddl-auto=none`. |
| `SPRING_DATASOURCE_PASSWORD` hoặc `DB_PASSWORD` | Mật khẩu MySQL cấp ngoài repo. `DB_PASSWORD` là biến thay thế của cấu hình mặc định khi chưa đặt `SPRING_DATASOURCE_PASSWORD`. |
| `JWT_SECRET` | Base64 của ít nhất 32 byte ngẫu nhiên. Giữ cùng khóa trên các tiến trình của một môi trường. JWT hết hạn sau 24 giờ với cấu hình mặc định. |
| `SPRING_PROFILES_ACTIVE=dev-bootstrap`, `BLUEMOON_DEV_ADMIN_USERNAME`, `BLUEMOON_DEV_ADMIN_PASSWORD` | Chỉ dùng khi cần tạo ADMIN đầu tiên trên DB phát triển trống. Bỏ ba biến khi khởi động bình thường. |

Lưu giá trị dùng chung trong kho bí mật hoặc cấu hình triển khai ngoài repo.

### Bước 3: Chạy Frontend (ReactJS)
Mở terminal tại thư mục gốc và chạy:
```bash
cd frontend
npm install
npm run dev
```
Trước lần chạy đầu, tạo file `frontend/.env.local` chứa đúng một dòng `VITE_USE_MOCK=false` để frontend gọi backend thật. Thiếu file này, frontend chạy bằng dữ liệu giả và không ghi gì vào MySQL.

Truy cập ứng dụng tại: `http://localhost:5173`

## 5. Hợp đồng và kiểm thử Backend

| Luồng | Hợp đồng API | Vai trò |
| --- | --- | --- |
| 1. Tài khoản | [Đăng ký, đăng nhập, hồ sơ, đổi mật khẩu và duyệt tài khoản](docs/integration/account-flow.md) | Đăng ký và đăng nhập công khai. JWT hợp lệ cho hồ sơ chính chủ. ADMIN duyệt, gán quyền và khóa. |
| 2. Cư trú | [Căn hộ, nhân khẩu, biến động và hiện diện](docs/integration/residency-flow.md) | MANAGER quản lý căn và cư dân. ACCOUNTANT dùng `GET/HEAD /api/apartments`. Mỗi căn trong kết quả GET có `id`, `apartmentCode`, `areaM2`. |
| 3. Loại phí và đợt thu | [Bộ lọc, đơn giá và sinh công nợ](docs/integration/flow3-fee-types-campaigns.md) | ADMIN, MANAGER, ACCOUNTANT đọc loại phí, quản lý đợt và sinh công nợ. Chỉ ADMIN tạo, sửa, ngừng loại phí. Xóa đợt yêu cầu ADMIN hoặc MANAGER. |
| 4. Thanh toán | [Thu một phần, thu đủ, đóng góp và chi tiết căn–đợt](docs/integration/flow4-payments-statistics.md) | ADMIN, MANAGER, ACCOUNTANT tra cứu và thu tiền. |
| 5. Xe và tiện ích | [Đăng ký xe, phí gửi xe và hóa đơn tiện ích](docs/integration/flow5-vehicles-utilities.md) | ADMIN, MANAGER, ACCOUNTANT quản lý xe và hóa đơn. Ngừng gửi, xóa xe hoặc xóa hóa đơn yêu cầu ADMIN hoặc MANAGER. |
| 6. Thống kê | [Sáu endpoint, nguồn dữ liệu và đối soát](docs/integration/flow6-statistics.md) | ADMIN, MANAGER, ACCOUNTANT. |

Chạy từ thư mục gốc trên PowerShell 7.2+ sau khi đặt `JAVA_HOME`. Lệnh tạo một MySQL loopback tạm với thư mục dữ liệu và cổng riêng, dùng schema/seed hiện hành và ảnh chụp lịch sử, bật toàn bộ nhóm integration test và kiểm tra bootstrap qua HTTP:

```powershell
pwsh -NoProfile -File backend/scripts/test-isolated-mysql.ps1 -MySqlBin 'C:\Program Files\MySQL\MySQL Server 8.4\bin'
```

Dùng `-Offline` nếu Maven Wrapper và mọi dependency đã có trong cache. Script in SHA, tổng Surefire theo lớp và thư mục báo cáo, rồi dừng các tiến trình tạm. Xem [quyền và biến kích hoạt test](docs/integration/residency-flow.md#chạy-kiểm-thử) nếu tự chuẩn bị MySQL biệt lập và chạy Maven Wrapper.

## 6. Quy ước làm việc Git của nhóm
* **Nhánh chính:** `main` (bản ổn định để demo), `develop` (nhánh tích hợp chung).
* **Không push trực tiếp lên `main` hoặc `develop`.**
* Khi làm tính năng mới:
  ```bash
  git checkout develop
  git pull origin develop
  git checkout -b feat/<ten-chuc-nang>
  ```
* Trước khi tạo Pull Request vào `develop`, luôn chạy `git fetch origin && git merge origin/develop` để xử lý xung đột (nếu có) trên máy cá nhân.

## 7. Thành viên nhóm
| STT | Họ và tên | MSSV | Phụ trách chính |
| :--- | :--- | :--- | :--- |
| 1 | `<Thành viên 1>` | `<MSSV>` | Leader, Auth & Security, Core Setup |
| 2 | `<Thành viên 2>` | `<MSSV>` | Quản lý Căn hộ, Hộ khẩu & Nhân khẩu |
| 3 | `<Thành viên 3>` | `<MSSV>` | Quản lý Khoản thu & Nghiệp vụ Thu phí (v1.0) |
| 4 | `<Thành viên 4>` | `<MSSV>` | Phí gửi xe, Điện/Nước/Internet (v2.0) & Thống kê |
| 5 | `<Thành viên 5>` | `<MSSV>` | Frontend Core, UI/UX & Kiểm thử (QA) |
