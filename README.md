# Hệ thống Quản lý Thu phí Chung cư BlueMoon (IT3180)

Ứng dụng web hỗ trợ Ban quản trị chung cư BlueMoon quản lý căn hộ, nhân khẩu, các khoản phí bắt buộc/tự nguyện (v1.0) và phí gửi xe, thu hộ điện nước internet (v2.0).

## 1. Công nghệ sử dụng
* **Backend:** Java 17+, Spring Boot (Web, Data JPA, Security + JWT, Validation), Maven
* **Frontend:** ReactJS (Vite), React Router, Axios, Ant Design
* **Database:** MySQL Server 8.0+

## 2. Yêu cầu môi trường
* JDK 17 trở lên (`java -version`)
* Node.js 18 trở lên (`node -v`)
* MySQL Server 8.0+ và MySQL Workbench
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

### Bước 1: Khởi tạo cơ sở dữ liệu (MySQL)
1. Mở MySQL Workbench và tạo database `bluemoon_db` (hoặc chạy trực tiếp script).
2. Chạy lần lượt 2 file trong thư mục `database/`:
    * `database/schema.sql` (tạo 9 bảng dữ liệu)
    * `database/seed_data.sql` (chèn dữ liệu mẫu)

### Bước 2: Chạy Backend (Spring Boot)
1. Mở thư mục gốc `bluemoon-fee-management` bằng IntelliJ IDEA.
2. Chuột phải vào `backend/pom.xml` → **Add as Maven Project** (chờ tải xong thư viện).
3. Bật Lombok: **Settings → Build, Execution, Deployment → Compiler → Annotation Processors → Enable annotation processing**.
4. Kiểm tra mật khẩu MySQL trong `backend/src/main/resources/application.properties` (mặc định dùng biến môi trường `DB_PASSWORD`, fallback `123456`).
5. Chạy file `backend/src/main/java/com/bluemoon/BackendApplication.java`.
6. Kiểm tra server chạy tại: `http://localhost:8080`

### Bước 3: Chạy Frontend (ReactJS)
Mở terminal tại thư mục gốc và chạy:
```bash
cd frontend
npm install
npm run dev
```
Truy cập ứng dụng tại: `http://localhost:5173`

## 5. Quy ước làm việc Git của nhóm
* **Nhánh chính:** `main` (bản ổn định để demo), `develop` (nhánh tích hợp chung).
* **Không push trực tiếp lên `main` hoặc `develop`.**
* Khi làm tính năng mới:
  ```bash
  git checkout develop
  git pull origin develop
  git checkout -b feat/<ten-chuc-nang>
  ```
* Trước khi tạo Pull Request vào `develop`, luôn chạy `git fetch origin && git merge origin/develop` để xử lý xung đột (nếu có) trên máy cá nhân.

## 6. Thành viên nhóm
| STT | Họ và tên | MSSV | Phụ trách chính |
| :--- | :--- | :--- | :--- |
| 1 | `<Thành viên 1>` | `<MSSV>` | Leader, Auth & Security, Core Setup |
| 2 | `<Thành viên 2>` | `<MSSV>` | Quản lý Căn hộ, Hộ khẩu & Nhân khẩu |
| 3 | `<Thành viên 3>` | `<MSSV>` | Quản lý Khoản thu & Nghiệp vụ Thu phí (v1.0) |
| 4 | `<Thành viên 4>` | `<MSSV>` | Phí gửi xe, Điện/Nước/Internet (v2.0) & Thống kê |
| 5 | `<Thành viên 5>` | `<MSSV>` | Frontend Core, UI/UX & Kiểm thử (QA) |