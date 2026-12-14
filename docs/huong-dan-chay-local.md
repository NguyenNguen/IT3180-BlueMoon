# Hướng dẫn chạy BlueMoon trên máy cá nhân (Windows)

Dành cho thành viên lấy code từ nhánh `develop` về để chạy và test. Các lệnh dưới đây dùng **PowerShell** có sẵn của Windows (5.1). Đường dẫn ví dụ `D:\IT3180-BlueMoon` — thay bằng thư mục repo trên máy bạn.

Cần cài sẵn: **Git**, **JDK 21** (`java -version`, `JAVA_HOME`), **Node.js 20.19+ hoặc 22.12+** (`node -v`), **MySQL Server 8** + **MySQL Workbench**.

---

## A. Cài đặt lần đầu

### 1. Lấy code

```powershell
git clone https://github.com/NguyenNguen/IT3180-BlueMoon.git D:\IT3180-BlueMoon
cd D:\IT3180-BlueMoon
git checkout develop
git pull origin develop
```

Đã clone từ trước thì chỉ cần 3 lệnh cuối.

### 2. Tạo database

Mở MySQL Workbench, kết nối bằng tài khoản `root`, rồi:

1. **File → Open SQL Script…** chọn `database/bluemoon_schema.sql` → bấm ⚡ (Execute) để chạy cả file (tự động xóa và tạo mới `bluemoon_db`).
2. Mở tiếp `database/bluemoon_seed.sql` → ⚡. File seed chỉ chạy **một lần** trên DB mới (chạy lại sẽ lỗi trùng dữ liệu).
3. Kiểm tra: chạy `USE bluemoon_db; SELECT username, role FROM users;` thấy các dòng `admin`, `manager1`, `ketoan1`, `pending_user` là được.

> Đã có `bluemoon_db` cũ từ trước? Xem mục [B.2](#2-nếu-thư-mục-database-có-thay-đổi) để tạo lại.

### 3. Đặt biến môi trường cho backend (làm một lần)

Backend cần 2 biến: mật khẩu MySQL `root` và khóa ký JWT. Chạy trong PowerShell, **thay `mat_khau_mysql`** bằng mật khẩu root MySQL của bạn:

```powershell
[Environment]::SetEnvironmentVariable('DB_PASSWORD', 'mat_khau_mysql', 'User')

$b = New-Object byte[] 32
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b)
[Environment]::SetEnvironmentVariable('JWT_SECRET', [Convert]::ToBase64String($b), 'User')
```

Sau đó **đóng hết cửa sổ PowerShell / VS Code / IntelliJ và mở lại** để nhận biến mới. Kiểm tra:

```powershell
$env:JWT_SECRET.Length   # phải ra 44
```

> `JWT_SECRET` phải là chuỗi base64 của ít nhất 32 byte. Gõ tay chuỗi ngắn kiểu `abcd` sẽ làm đăng nhập lỗi 500.
>
> Nếu máy cài nhiều phiên bản Java (VD cả JRE 8 và JDK 21), đặt thêm `JAVA_HOME` trỏ tới thư mục JDK 21: `[Environment]::SetEnvironmentVariable('JAVA_HOME', 'C:\Program Files\Java\jdk-21...', 'User')`.

### 4. Chạy backend

```powershell
cd D:\IT3180-BlueMoon\backend
.\mvnw.cmd spring-boot:run
```

Lần đầu Maven tải thư viện mất vài phút. Chạy xong khi thấy dòng `Started BackendApplication ...`. Backend ở `http://localhost:8080`. **Giữ nguyên cửa sổ này**, dừng bằng `Ctrl+C`.

### 5. Chạy frontend

Mở **một cửa sổ PowerShell khác**:

```powershell
cd D:\IT3180-BlueMoon\frontend
Set-Content .env.local 'VITE_USE_MOCK=false' -Encoding ascii
npm.cmd install
npm.cmd run dev
```

Mở `http://localhost:5173`.

> **Quan trọng:** thiếu file `frontend/.env.local` thì frontend chạy bằng **dữ liệu giả** (mock) — vẫn đăng nhập và thao tác được nhưng không có gì được lưu vào MySQL. File này nằm trong `.gitignore` nên mỗi người phải tự tạo.
>
> Dùng `npm.cmd` thay cho `npm` vì PowerShell mặc định chặn script `npm.ps1`. Muốn gõ `npm` bình thường: `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned`.

### 6. Tạo mật khẩu cho tài khoản mẫu

Mật khẩu của các tài khoản trong seed là hash giả, **không đăng nhập được**. Cách nhanh nhất là mượn hash của một tài khoản bạn tự đăng ký:

1. Trên trang đăng nhập, chọn tab **Đăng ký**, tạo tài khoản `tam` với mật khẩu bạn muốn dùng (VD `Bluemoon@123`).
2. Trong Workbench chạy:

   ```sql
   USE bluemoon_db;
   SET @h = (SELECT password_hash FROM users WHERE username = 'tam');
   UPDATE users SET password_hash = @h WHERE username IN ('admin', 'manager1', 'ketoan1');
   DELETE FROM users WHERE username = 'tam';
   ```

3. Giờ đăng nhập được cả 3 vai trò bằng cùng một mật khẩu vừa đặt:

   | Tài khoản | Vai trò | Dùng để test |
   | --- | --- | --- |
   | `admin` | ADMIN | Duyệt / khóa tài khoản, khoản thu (loại phí), thống kê |
   | `manager1` | MANAGER | Căn hộ, nhân khẩu, biến động cư trú, xe, thống kê |
   | `ketoan1` | ACCOUNTANT | Đợt thu, thu phí, tiện ích, thống kê; xem căn hộ / nhân khẩu / xe ở dạng rút gọn |

   Test duyệt tài khoản: đăng ký thêm một tài khoản mới, đăng nhập `admin` → **Tài khoản → Chờ duyệt** → duyệt và chọn vai trò. (`pending_user` trong seed đã có vai trò nên không hiện ở danh sách chờ duyệt.)

> Backend đã trả trường `role` trong `GET /api/auth/me`, nên menu trái và các nút thao tác tự ẩn/hiện theo vai trò (backend vẫn kiểm tra quyền độc lập và trả `403` nếu vượt quyền). Nếu trình duyệt còn lưu phiên đăng nhập cũ chưa có `role`, hãy đăng xuất và đăng nhập lại.

---

## B. Mỗi lần cập nhật code mới từ `develop`

### 1. Lấy code

Dừng backend và frontend (`Ctrl+C` ở hai cửa sổ), rồi:

```powershell
cd D:\IT3180-BlueMoon
git checkout develop
git pull origin develop
git diff --stat ORIG_HEAD HEAD -- database frontend/package.json
```

Lệnh cuối cho biết lần cập nhật này có đổi database hay thư viện frontend không. Không in ra gì thì bỏ qua bước 2 và phần `npm.cmd install` ở bước 3.

Đang làm trên nhánh tính năng của mình thì sau khi pull `develop`: `git checkout feat/<ten-nhanh>` rồi `git merge develop`.

### 2. Nếu thư mục `database/` có thay đổi

Chạy lại [A.2](#2-tạo-database) và [A.6](#6-tạo-mật-khẩu-cho-tài-khoản-mẫu) để tạo lại DB mới nhất (**lưu ý:** `database/bluemoon_schema.sql` có sẵn `DROP DATABASE IF EXISTS bluemoon_db;` nên sẽ xóa dữ liệu cũ trên máy bạn).

### 3. Chạy lại

```powershell
# Cửa sổ 1
cd D:\IT3180-BlueMoon\backend
.\mvnw.cmd spring-boot:run

# Cửa sổ 2
cd D:\IT3180-BlueMoon\frontend
npm.cmd install      # chỉ cần khi package.json đổi, chạy thừa cũng không sao
npm.cmd run dev
```

Biến môi trường và file `.env.local` giữ nguyên, không phải làm lại.

---

## C. Lỗi thường gặp

| Hiện tượng | Nguyên nhân / cách sửa |
| --- | --- |
| `mvnw.cmd is not recognized` | Phải đứng trong thư mục `backend` và gõ `.\mvnw.cmd` (có `.\`). |
| `npm.ps1 cannot be loaded because running scripts is disabled` | Dùng `npm.cmd`, hoặc `Set-ExecutionPolicy -Scope CurrentUser RemoteSigned`. |
| Dùng **cmd** gõ `cd D:\...` mà vẫn ở ổ C | cmd cần `cd /d D:\IT3180-BlueMoon`. |
| Backend báo `Access denied for user 'root'` | `DB_PASSWORD` sai hoặc chưa mở lại terminal sau khi đặt biến (A.3). |
| Backend báo `Communications link failure` | MySQL chưa chạy: mở **Services** → khởi động `MySQL80`. |
| Backend báo `Port 8080 was already in use` | Đang có một backend khác chạy. Đóng cửa sổ đó, hoặc `netstat -ano \| findstr :8080` rồi tắt tiến trình. |
| Đăng nhập báo "lỗi ngoài ý muốn trên máy chủ"; log backend có `DecodingException` hoặc `WeakKeyException` | `JWT_SECRET` sai định dạng hoặc quá ngắn. Làm lại A.3 (độ dài phải là 44), mở terminal mới, chạy lại backend. |
| Đăng nhập `admin` báo sai mật khẩu | Chưa làm A.6. |
| Đăng nhập tài khoản vừa đăng ký báo chưa được duyệt | Tài khoản mới cần `admin` duyệt và gán vai trò ở **Tài khoản → Chờ duyệt**. |
| Thao tác trên web nhưng MySQL không có dữ liệu mới | Thiếu `frontend/.env.local` (A.5). Tạo file rồi tắt và chạy lại `npm.cmd run dev`. |
| Workbench báo `No database selected` | Chạy `USE bluemoon_db;` trước câu lệnh. |
| Chạy `bluemoon_seed.sql` báo `Duplicate entry` | Seed đã được nạp rồi. Muốn nạp lại thì làm theo B.2. |
