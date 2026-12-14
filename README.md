# Hệ thống Quản lý Thu phí và Cư trú Chung cư BlueMoon (IT4082)

Ứng dụng web hỗ trợ Ban quản trị chung cư BlueMoon quản lý căn hộ, nhân khẩu, biến động cư trú, các khoản phí bắt buộc/tự nguyện, phí gửi xe, thu hộ điện–nước–Internet và thống kê tài chính theo từng vai trò.

* **Học phần:** IT4082 – Kỹ thuật phần mềm (Mã lớp: `171199`)
* **Giảng viên hướng dẫn:** TS. Trần Nhật Hóa
* **Nhóm thực hiện:** Nhóm 20 — Trường CNTT & Truyền thông, Đại học Bách khoa Hà Nội

---

## 1. Công nghệ sử dụng

* **Backend:** Java 21, Spring Boot 4.2.0 (Web MVC, Data JPA, Security, Validation), JJWT 0.12.6, Lombok, Maven Wrapper (Maven 3.10.2)
* **Frontend:** React 19.3.1, Vite 8.4.1, React Router 7.18.7, Ant Design 6.7.2, Axios 1.22.0, Day.js 1.11.23
* **Database:** MySQL Server 8.0+ (khuyến nghị MySQL 8.4 cho kịch bản nghiệm thu tự động)

## 2. Yêu cầu môi trường

* **JDK 21** trở lên (`java -version`, `JAVA_HOME`). File `backend/pom.xml` biên dịch theo Java 21.
* **Node.js 20.19+ hoặc 22.12+** và `npm` (`node -v`). Vite 8.4.1 yêu cầu nhánh 20 từ 20.19 hoặc từ 22.12 trở lên.
* **MySQL Server 8.0+** kèm CLI `mysql` (có thể dùng MySQL Workbench). Các kịch bản nghiệm thu tự động dùng MySQL 8.4.
* **IDE khuyến nghị:** IntelliJ IDEA (Backend) / VS Code (Frontend).

## 3. Cấu trúc thư mục

```text
bluemoon-fee-management/
├── backend/                          # Mã nguồn Java Spring Boot (cổng 8080)
│   ├── scripts/
│   │   └── test-isolated-mysql.ps1   # Script chạy kiểm thử trên MySQL loopback biệt lập
│   └── src/main/java/com/bluemoon/
│       ├── config/                   # SecurityConfig, DevAdminBootstrap, StatisticTimeConfig
│       ├── controller/               # 11 REST Controller + Roles
│       ├── dto/                      # Request/Response DTO theo từng luồng nghiệp vụ & common
│       ├── entity/                   # 11 JPA Entity ánh xạ 11 bảng MySQL
│       ├── exception/                # GlobalExceptionHandler & 4 custom exception
│       ├── repository/               # 11 Spring Data JPA Repository
│       ├── security/                 # JwtService, JwtAuthenticationFilter, CustomUserDetailsService, EntryPoint
│       ├── service/                  # 12 lớp xử lý nghiệp vụ
│       └── util/                     # Pagination, BcryptPasswordLength, BillingAmounts
├── frontend/                         # Mã nguồn React + Vite (cổng 5173)
│   └── src/
│       ├── api/                      # axiosClient và các module gọi API theo nghiệp vụ
│       ├── components/               # Layout, Header, Sidebar và các modal biểu mẫu
│       ├── pages/                    # 10 trang chức năng (đăng nhập, tổng quan, 8 trang quản lý)
│       ├── routes/                   # AppRoutes, ProtectedRoute, menuConfig
│       ├── theme/                    # Cấu hình giao diện Ant Design
│       └── utils/                    # auth, date, enums, form, format, table
├── database/                         # Cơ sở dữ liệu MySQL
│   ├── bluemoon_schema.sql           # Khởi tạo database bluemoon_db (11 bảng)
│   └── bluemoon_seed.sql             # Dữ liệu mẫu dùng thử (chạy 1 lần)
└── docs/                             # Tài liệu, sơ đồ UML và báo cáo IT4082
    ├── diagrams/                     # Sơ đồ thiết kế (ERD, class_diagram, relationship_diagram, usecase_diagram)
    ├── integration/                  # Hợp đồng API của 6 luồng nghiệp vụ (flow1–flow6)
    ├── report/                       # Báo cáo bài tập lớn (BaoCaoKTPM_Nhom20.pdf)
    └── huong-dan-chay-local.md       # Hướng dẫn cài đặt chi tiết trên Windows
```

---

## 4. Hướng dẫn cài đặt và chạy dự án

> **Thành viên chạy thử trên Windows:** xem [hướng dẫn từng bước](docs/huong-dan-chay-local.md) — gồm tạo DB, biến môi trường, file `frontend/.env.local`, đổi mật khẩu tài khoản mẫu, cập nhật code từ `develop` và bảng xử lý lỗi thường gặp.

### Bước 1: Khởi tạo cơ sở dữ liệu (MySQL)
1. Dùng CLI `mysql -u <tài-khoản-DDL> -p` rồi chạy `source database/bluemoon_schema.sql` từ thư mục gốc *(lưu ý: file sẽ xóa và tạo mới database `bluemoon_db` với đủ 11 bảng, đã tích hợp toàn bộ cấu trúc cư trú và phân loại phí gửi xe)*.
2. Nếu dùng dữ liệu mẫu, chạy tiếp `source database/bluemoon_seed.sql` **đúng một lần**. Vì mật khẩu tài khoản mẫu (`admin`, `manager1`, `ketoan1`) là hash mẫu, cần đặt lại mật khẩu thật theo [mục A.6 của hướng dẫn local](docs/huong-dan-chay-local.md#6-tạo-mật-khẩu-cho-tài-khoản-mẫu).
3. Nếu khởi tạo từ DB trống (không nạp seed), tạo tài khoản `ADMIN` đầu tiên theo [hướng dẫn bootstrap](docs/integration/flow1-account.md#bootstrap-quản-trị-viên-trên-db-phát-triển-mới).

### Bước 2: Chạy Backend (Spring Boot)
Cấp cấu hình MySQL và khóa ký JWT qua biến môi trường. Ví dụ PowerShell 7 cho máy phát triển:

```powershell
$env:SPRING_DATASOURCE_URL = 'jdbc:mysql://127.0.0.1:3306/bluemoon_db?useSSL=false&serverTimezone=Asia/Ho_Chi_Minh&allowPublicKeyRetrieval=true'
$env:SPRING_DATASOURCE_USERNAME = 'bluemoon_app_example'
$env:SPRING_DATASOURCE_PASSWORD = Read-Host 'Mật khẩu MySQL cục bộ' -MaskInput
$env:JWT_SECRET = [Convert]::ToBase64String([System.Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
Set-Location backend
.\mvnw.cmd --batch-mode --no-transfer-progress spring-boot:run
```

Trên Linux/macOS, dùng `./mvnw`. Có thể đóng gói bằng `-DskipTests package` rồi chạy `java -jar target/backend-0.0.1-SNAPSHOT.jar`. Backend mặc định chạy ở cổng `8080` (có thể đổi bằng `SERVER_PORT`). Nếu chạy từ IntelliJ IDEA, mở `backend/pom.xml` và cấp cùng các biến môi trường cho cấu hình chạy `BackendApplication`.

| Biến môi trường | Ý nghĩa & cấu hình Backend |
| --- | --- |
| `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME` | Nên dùng URL và tài khoản MySQL riêng cho ứng dụng. Mặc định trỏ tới `localhost:3306/bluemoon_db`, user `root`, Hibernate `ddl-auto=none`. |
| `SPRING_DATASOURCE_PASSWORD` hoặc `DB_PASSWORD` | Mật khẩu MySQL cấp ngoài repo (`DB_PASSWORD` được dùng khi chưa đặt `SPRING_DATASOURCE_PASSWORD`). |
| `JWT_SECRET` | Chuỗi Base64 của ít nhất 32 byte ngẫu nhiên (độ dài tối thiểu 44 ký tự). Giữ cố định trong cùng môi trường; JWT hết hạn sau 24 giờ. |
| `SPRING_PROFILES_ACTIVE=dev-bootstrap`, `BLUEMOON_DEV_ADMIN_USERNAME`, `BLUEMOON_DEV_ADMIN_PASSWORD` | Chỉ dùng một lần khi cần tạo `ADMIN` đầu tiên trên DB phát triển trống; gỡ bỏ cả 3 biến khi chạy bình thường. |

### Bước 3: Chạy Frontend (ReactJS)
Mở một cửa sổ terminal mới tại thư mục gốc và chạy:

```bash
cd frontend
npm install
npm run dev
```

* Trước lần chạy đầu, tạo file `frontend/.env.local` chứa đúng một dòng `VITE_USE_MOCK=false` để kết nối Backend thật. Thiếu file này, giao diện chạy bằng dữ liệu giả và không lưu vào MySQL.
* Trên Windows PowerShell 5.1, nếu bị chặn script `npm.ps1`, hãy dùng `npm.cmd install` và `npm.cmd run dev`.

Truy cập ứng dụng tại: `http://localhost:5173`

---

## 5. Phân quyền, Hợp đồng API và Kiểm thử Backend

### Ma trận phân quyền tổng quan

| Chức năng | `ADMIN` | `MANAGER` | `ACCOUNTANT` |
| --- | :---: | :---: | :---: |
| Hồ sơ cá nhân & đổi mật khẩu | Có | Có | Có |
| Duyệt, khóa và mở khóa tài khoản | Toàn quyền | — | — |
| Danh mục loại phí (tạo, sửa, ngừng) | Toàn quyền | Đọc qua API | Xem |
| Căn hộ, cư dân & biến động cư trú | — | Toàn quyền | Xem rút gọn |
| Phương tiện gửi xe (đăng ký, sửa, ngừng) | — | Toàn quyền | Xem |
| Đợt thu, sinh công nợ & xóa đợt | — | — | Toàn quyền |
| Thu phí & ghi nhận đóng góp | — | — | Toàn quyền |
| Hóa đơn thu hộ Điện, Nước, Internet | — | — | Toàn quyền |
| Thống kê & tra cứu báo cáo | Chỉ xem | Chỉ xem | Chỉ xem |

### Hợp đồng 6 luồng nghiệp vụ

| Luồng | Hợp đồng API | Phạm vi vai trò |
| --- | --- | --- |
| 1. Tài khoản | [Đăng ký, đăng nhập, hồ sơ, đổi mật khẩu và duyệt tài khoản](docs/integration/flow1-account.md) | Đăng ký và đăng nhập công khai. JWT hợp lệ cho hồ sơ chính chủ (`GET /api/auth/me` trả kèm `role`). `ADMIN` duyệt, gán quyền và khóa/mở khóa. |
| 2. Cư trú | [Căn hộ, nhân khẩu, biến động và hiện diện](docs/integration/flow2-residency.md) | `MANAGER` toàn quyền với căn, cư dân và biến động. `ACCOUNTANT` chỉ đọc bản rút gọn: căn (`id`, `apartmentCode`, `areaM2`), cư dân (`id`, `apartmentId`, `fullName`) và biến động tóm tắt. `ADMIN` nhận `403`. |
| 3. Loại phí và đợt thu | [Bộ lọc, đơn giá và sinh công nợ](docs/integration/flow3-fee-types-campaigns.md) | Chỉ `ADMIN` tạo, sửa, ngừng loại phí; cả ba vai trò đọc được loại phí qua API. Chỉ `ACCOUNTANT` quản lý đợt thu: tạo, sửa, sinh công nợ, xóa. |
| 4. Thanh toán | [Thu một phần, thu đủ, đóng góp và chi tiết căn–đợt](docs/integration/flow4-payments-statistics.md) | Chỉ `ACCOUNTANT` tra cứu và thu tiền. |
| 5. Xe và tiện ích | [Đăng ký xe, phí gửi xe và hóa đơn tiện ích](docs/integration/flow5-vehicles-utilities.md) | Xe: `MANAGER` đăng ký, sửa, ngừng gửi; `ACCOUNTANT` chỉ xem. Hóa đơn tiện ích: chỉ `ACCOUNTANT` (kể cả nhập lô và xóa). `ADMIN` nhận `403` ở cả hai. |
| 6. Thống kê | [Sáu endpoint, nguồn dữ liệu và đối soát](docs/integration/flow6-statistics.md) | `ADMIN`, `MANAGER`, `ACCOUNTANT` (chỉ xem). |

### Chạy kiểm thử tự động (MySQL biệt lập)

Chạy từ thư mục gốc trên PowerShell 7.2+ sau khi đặt `JAVA_HOME`. Script tự dựng một MySQL loopback tạm với thư mục dữ liệu và cổng riêng, nạp `database/bluemoon_schema.sql` và `database/bluemoon_seed.sql`, chạy toàn bộ bộ kiểm thử tích hợp và kiểm tra bootstrap qua HTTP:

```powershell
pwsh -NoProfile -File backend/scripts/test-isolated-mysql.ps1 -MySqlBin 'C:\Program Files\MySQL\MySQL Server 8.4\bin'
```

Dùng thêm cờ `-Offline` nếu Maven Wrapper và các dependency đã có sẵn trong cache cục bộ. Script in SHA, tổng hợp báo cáo Surefire theo từng lớp test và tự dọn tiến trình tạm. Xem chi tiết tại [mục chạy kiểm thử](docs/integration/flow2-residency.md#chạy-kiểm-thử).

---

## 6. Quy ước làm việc Git của nhóm

* **Nhánh chính:** `main` (bản ổn định để demo), `develop` (nhánh tích hợp chung).
* **Không push trực tiếp lên `main` hoặc `develop`.**
* Khi làm tính năng mới:
  ```bash
  git checkout develop
  git pull origin develop
  git checkout -b feat/<ten-chuc-nang>
  ```
* Trước khi tạo Pull Request vào `develop`, luôn chạy `git fetch origin && git merge origin/develop` để xử lý xung đột trên máy cá nhân.

## 7. Thành viên nhóm (Nhóm 20)

| STT | Họ và tên | MSSV | Lớp | Phụ trách chính |
| :--- | :--- | :--- | :--- | :--- |
| 1 | Phạm Viết Cường | 202416875 | Việt-Nhật 02 | BE, vẽ UML |
| 2 | Phạm Minh Hùng | 202416928 | Việt-Nhật 03 | FE, vẽ UML, rà soát báo cáo |
| 3 | Nguyễn Vũ Anh | 202416856 | Việt-Nhật 03 | BE, vẽ UML, rà soát báo cáo |
| 4 | Nguyễn Công Được | 202416901 | Việt-Nhật 04 | BE, viết báo cáo |
| 5 | Đinh Việt Hoàng | 202416917 | Việt-Nhật 04 | FE, kiểm thử |
