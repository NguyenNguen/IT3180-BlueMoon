# Flow 3: Quản lý Loại phí, Đợt thu & Sinh công nợ tự động

Tài liệu này mô tả chi tiết kiến trúc, danh sách API, ràng buộc dữ liệu (DTO) và luồng tương tác giữa các tầng (**Controller $\rightarrow$ Service $\rightarrow$ Database**) cho **Luồng 3** trong hệ thống **BlueMoon Fee Management**.

---

## 1. Tổng quan các file tham gia

| Tầng | Tên file | Đường dẫn / Vai trò chính |
| :--- | :--- | :--- |
| **Controller** | `FeeTypeController.java` | Cổng API `/api/fee-types` quản lý danh mục các loại phí và đơn giá gốc. |
| **Controller** | `FeeCampaignController.java` | Cổng API `/api/fee-campaigns` quản lý các đợt thu theo kỳ và kích hoạt sinh công nợ. |
| **DTO** | `FeeTypeRequest.java` / `FeeTypeResponse.java` | Kiểm tra dữ liệu đầu vào và đóng gói JSON trả về cho Loại phí. |
| **DTO** | `FeeCampaignRequest.java` / `FeeCampaignResponse.java` | Kiểm tra dữ liệu đầu vào và đóng gói JSON trả về cho Đợt thu. |
| **Service** | `FeeTypeService.java` | Xử lý nghiệp vụ CRUD và xóa mềm (deactivate) loại phí. |
| **Service** | `FeeCampaignService.java` | Xử lý tạo đợt thu (chốt đơn giá), cập nhật/xóa an toàn và sinh công nợ hàng loạt. |
| **Database** | `fee_types`, `fee_campaigns`, `apartments`, `payments`, `users`, `vehicles` | Các bảng lưu trữ dữ liệu liên quan trong `bluemoon_db`. |

---

## 2. Giai đoạn 3A: Quản lý Danh mục Loại phí (`/api/fee-types`)

Đây là bước định nghĩa khung phí gốc (Phí dịch vụ, Phí quản lý, Quỹ vì người nghèo, Phí gửi xe...).

### Danh sách API

| Method | Endpoint | Hàm Controller | Hàm Service được gọi | Quyền (`@PreAuthorize`) |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/api/fee-types` | `getAllFeeTypes(category, activeOnly)` | `feeTypeService.getAll(category, activeOnly)` | `ADMIN`, `MANAGER`, `ACCOUNTANT` |
| `GET` | `/api/fee-types/{id}` | `getFeeTypeById(id)` | `feeTypeService.getById(id)` | `ADMIN`, `MANAGER`, `ACCOUNTANT` |
| `POST` | `/api/fee-types` | `createFeeType(request)` | `feeTypeService.create(request)` | `ADMIN` |
| `PUT` | `/api/fee-types/{id}` | `updateFeeType(id, request)` | `feeTypeService.update(id, request)` | `ADMIN` |
| `DELETE` | `/api/fee-types/{id}` | `deactivateFeeType(id)` | `feeTypeService.deactivate(id)` | `ADMIN` |

### Ràng buộc dữ liệu (`FeeTypeRequest` & `FeeTypeResponse`)
* **Đầu vào (`FeeTypeRequest`):**
  * `name`: Bắt buộc (`@NotBlank`), tối đa 150 ký tự.
  * `category`: Bắt buộc (`@NotBlank`) — nhóm phí (`BAT_BUOC`, `TU_NGUYEN`, `GUI_XE`, `TIEN_ICH`).
  * `parkingVehicleType`: `XE_MAY` hoặc `O_TO` khi tạo loại thuộc nhóm `GUI_XE`. Khi sửa một loại phí gửi xe đã có, bỏ trường này để giữ phân loại hiện tại.
  * `unitPrice`: Bắt buộc, từ 0 đến 9.999.999.999,99, tối đa hai chữ số thập phân theo `DECIMAL(12,2)`.
  * `unit`: Tối đa 50 ký tự (VD: `VND/m2/thang`, `VND/xe/thang`, `Tự nguyện`).
  * `description`, `isActive`: Tùy chọn.
* **Đầu ra (`FeeTypeResponse`):** Trả về `id`, `name`, `category`, `parkingVehicleType`, `unitPrice`, `unit`, `description`, `isActive`. `GUI_XE` với `parkingVehicleType=null` là loại phí cũ cần xác minh.

### Luồng xử lý chi tiết trong `FeeTypeService`
1. **`getAll(category, activeOnly)` & `getById(id)`.** Hai bộ lọc kết hợp bằng AND. `category` nhận mã nhóm, bỏ khoảng trắng đầu/cuối và chuẩn hóa hoa/thường. Mã sai trả `400`. `activeOnly=true` chỉ lấy loại phí hoạt động. Khi bỏ qua hoặc truyền `false`, API lấy cả loại phí đang và đã ngừng hoạt động theo các điều kiện còn lại.
2. **`create(request)`.** Kiểm tra nhóm phí và tên. Tên trùng sau khi chuẩn hóa khoảng trắng, so sánh không phân biệt hoa/thường, trả `400`. Tạo thành công trả `201`.
3. **`update(id, request)`.** Cập nhật tên, đơn giá, đơn vị, mô tả và trạng thái, kiểm tra tên trùng với loại phí khác khi đổi tên. Tên hiển thị sửa độc lập với loại xe. Khi đã có đợt liên kết, đổi nhóm phí hoặc đổi `parkingVehicleType` đã xác nhận trả `409`. Quản trị viên có thể điền phân loại cho đợt cũ chưa xác minh. Đơn giá mới áp dụng cho các đợt tạo sau.
4. **`deactivate(id)`.** Đặt `is_active = false` và trả `204`. Loại phí ngừng hoạt động vẫn liên kết với các đợt cũ. Tạo đợt mới từ loại phí này trả `400`.

---

## 3. Giai đoạn 3B: Quản lý Đợt thu & Sinh công nợ (`/api/fee-campaigns`)

Sau khi có loại phí, Ban quản trị tạo các đợt thu cụ thể theo tháng/năm và kích hoạt tính năng sinh công nợ tự động cho các căn hộ.

### Danh sách API

| Method | Endpoint | Hàm Controller | Hàm Service được gọi | Quyền (`@PreAuthorize`) |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/api/fee-campaigns` | `getAllCampaigns(year, month, feeTypeId)` | `feeCampaignService.getAll(year, month, feeTypeId)` | `ADMIN`, `MANAGER`, `ACCOUNTANT` |
| `GET` | `/api/fee-campaigns/{id}` | `getCampaignById(id)` | `feeCampaignService.getById(id)` | `ADMIN`, `MANAGER`, `ACCOUNTANT` |
| `POST` | `/api/fee-campaigns` | `createCampaign(request)` | `feeCampaignService.create(request)` | `ADMIN`, `MANAGER`, `ACCOUNTANT` |
| `PUT` | `/api/fee-campaigns/{id}` | `updateCampaign(id, request)` | `feeCampaignService.update(id, request)` | `ADMIN`, `MANAGER`, `ACCOUNTANT` |
| `DELETE` | `/api/fee-campaigns/{id}` | `deleteCampaign(id)` | `feeCampaignService.delete(id)` | `ADMIN`, `MANAGER` |
| `POST` | `/api/fee-campaigns/{id}/generate-payments` | `generatePayments(id)` | `feeCampaignService.generatePaymentsForCampaign(id)` | `ADMIN`, `MANAGER`, `ACCOUNTANT` |

### Bộ lọc `GET /api/fee-campaigns`

| Tham số tùy chọn | Giá trị | Kết quả khi dùng riêng |
| --- | --- | --- |
| `year` | Số nguyên từ 2020 | Các đợt trong năm, gồm đợt có `billingMonth = null`. |
| `month` | Số nguyên 1–12 | Các đợt đúng tháng ở mọi năm. |
| `feeTypeId` | ID loại phí, số nguyên dương | Các đợt dùng loại phí đã chọn. |

Mỗi điều kiện đã truyền phải khớp. Ví dụ `?year=2034&month=2&feeTypeId=7` chỉ trả các đợt của loại phí 7 trong tháng 2/2034. Lọc theo tháng chỉ khớp đợt có tháng tương ứng. Giá trị rỗng, sai kiểu hoặc ngoài phạm vi của ba tham số trên trả `400`. ID dương hợp lệ nhưng không có đợt khớp trả `200` với `[]`. Các query parameter khác được bỏ qua. Bỏ cả ba bộ lọc trả toàn bộ đợt thu.

### Ràng buộc dữ liệu (`FeeCampaignRequest` & `FeeCampaignResponse`)
* **Đầu vào (`FeeCampaignRequest`):**
  * `feeTypeId`: Bắt buộc (`@NotNull`).
  * `title`: Bắt buộc (`@NotBlank`), tối đa 200 ký tự (VD: *"Phí quản lý Tháng 12/2026"*).
  * `billingMonth`: Giá trị từ `1` đến `12` (có thể `null` với quỹ tự nguyện thu theo năm/đợt).
  * `billingYear`: Bắt buộc (`@NotNull`), tối thiểu `2020`.
  * `startDate`: Bắt buộc (`@NotNull`).
  * `dueDate`: Hạn nộp tùy chọn, từ ngày bắt đầu trở đi.
* **Đầu ra (`FeeCampaignResponse`):** Chứa `id`, `feeTypeId`, `feeTypeName`, `feeCategory`, `parkingVehicleType`, `title`, `unitPrice`, `billingMonth`, `billingYear`, `startDate`, `dueDate`, `createdById`, `createdByName`, `createdAt`.

### Luồng xử lý chi tiết trong `FeeCampaignService`
1. **`create(request)` — Tạo đợt thu & Chốt đơn giá:**
   * Tìm loại phí theo `feeTypeId` trong bảng `fee_types`.
   * **Chốt cứng đơn giá (`unitPrice`):** Sao chép đơn giá hiện tại của `fee_types` lưu cố định vào đợt thu. Nhờ vậy, nếu sau này Admin thay đổi đơn giá gốc, các đợt thu cũ vẫn giữ nguyên mức giá tại thời điểm phát hành.
   * Lấy người dùng đang đăng nhập từ Security Context để gán `created_by` (liên kết `users`).
   * Lưu vào bảng `fee_campaigns` và trả về `FeeCampaignResponse` (HTTP `201 Created`).
2. **`generatePaymentsForCampaign(id)` — Sinh công nợ tự động (Cầu nối sang Flow 4):**
   * Đọc thông tin đợt thu theo `id` từ `fee_campaigns` (kèm nhóm phí và `unitPrice` đã chốt).
   * Với các đợt có sinh nợ, dùng căn `OCCUPIED` tại thời điểm chạy. Trạng thái căn do luồng căn hộ quản lý.
   * `BAT_BUOC` tính `area_m2` $\times$ đơn giá đã chốt. `GUI_XE` nhân đơn giá đã chốt với số xe `ACTIVE` có `vehicleType` bằng đúng `parkingVehicleType` của loại phí. Chỉ tạo công nợ khi có ít nhất một xe phù hợp. Tạo đợt hoặc sinh nợ cho loại phí gửi xe chưa phân loại trả `409`. Đợt thuộc loại `TIEN_ICH` hiện dùng đơn giá cố định theo căn. [Nâng cấp phân loại xe và mốc tính phí](flow5-vehicles-utilities.md#từ-đăng-ký-xe-đến-công-nợ-gửi-xe)
   * Đợt `TU_NGUYEN` trả `400` khi gọi sinh nợ. Lần đóng góp đầu tạo bản ghi theo [luồng 4](flow4-payments-statistics.md).
   * Làm tròn `amountDue` đến hai chữ số thập phân theo `HALF_UP`. Một khoản vượt giới hạn `DECIMAL(12,2)` làm cả yêu cầu trả `400` và không ghi lô. Bản ghi mới có trạng thái `CHUA_NOP` và `amountPaid = 0`.
   * API trả `campaignId`, `campaignTitle`, `generatedCount`, `skippedCount`, `message`. `generatedCount` đếm dòng mới. `skippedCount` đếm căn `OCCUPIED` đã có bản ghi trong đợt, kể cả sau khi đã thu tiền. Căn không đủ xe để tạo dòng mới nằm ngoài hai số đếm. Các yêu cầu sinh nợ cùng đợt được xử lý tuần tự, giữ nguyên số tiền và trạng thái của dòng đã lập. Có thể sinh thêm cho căn mới đủ điều kiện ở lần chạy sau.
3. **`getAll(year, month, feeTypeId)` & `getById(id)`:** Lọc danh sách hoặc xem chi tiết đợt thu.
4. **`update(id, request)`.** Cập nhật tiêu đề, kỳ thu, ngày bắt đầu và hạn nộp. `feeTypeId` trong payload phải trùng với loại phí đã lưu, thử đổi trả `400`. Đơn giá đã chốt được giữ qua các lần cập nhật.
5. **`delete(id)`.** Chỉ xóa đợt chưa có dòng `payments`, trả `204`. Đợt đã có dòng công nợ hoặc số tiền đã thu trả `400`.

D4 vẫn cần chốt mốc xác định căn, số xe theo kỳ và cách biểu diễn khoản phải thu bằng 0. Các quy tắc trên mô tả cách API hiện tính và sinh nợ.

---

## 4. Sơ đồ luồng tương tác (Sequence Diagram)

~~~mermaid
sequenceDiagram
    actor BQT as Ban Quản Trị (Frontend)
    participant FTC as FeeTypeController
    participant FTS as FeeTypeService
    participant FCC as FeeCampaignController
    participant FCS as FeeCampaignService
    participant DB as MySQL (bluemoon_db)

    Note over BQT,DB: Giai đoạn 3A: Tạo loại phí (Chỉ ADMIN)
    BQT->>FTC: POST /api/fee-types (FeeTypeRequest)
    FTC->>FTS: create(request)
    FTS->>DB: INSERT INTO fee_types
    DB-->>FTS: FeeType entity
    FTS-->>FTC: FeeTypeResponse
    FTC-->>BQT: 201 Created

    Note over BQT,DB: Giai đoạn 3B: Mở đợt thu & Sinh công nợ
    BQT->>FCC: POST /api/fee-campaigns (FeeCampaignRequest)
    FCC->>FCS: create(request)
    FCS->>DB: SELECT unit_price FROM fee_types
    FCS->>DB: INSERT INTO fee_campaigns (chốt unitPrice, created_by)
    DB-->>FCS: FeeCampaign entity
    FCS-->>FCC: FeeCampaignResponse
    FCC-->>BQT: 201 Created

    BQT->>FCC: POST /api/fee-campaigns/{id}/generate-payments
    FCC->>FCS: generatePaymentsForCampaign(id)
    FCS->>DB: Khóa đợt thu, đọc căn OCCUPIED và các dòng đã lập
    FCS->>DB: INSERT INTO payments (amount_due, status = 'CHUA_NOP')
    DB-->>FCS: Kết quả sinh công nợ
    FCS-->>FCC: generatedCount và skippedCount
    FCC-->>BQT: 200 OK
~~~
