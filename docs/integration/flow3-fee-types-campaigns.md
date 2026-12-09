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
  * `unitPrice`: Bắt buộc (`@NotNull`), không được âm (`>= 0.0`).
  * `unit`: Tối đa 50 ký tự (VD: `VND/m2/thang`, `VND/xe/thang`, `Tự nguyện`).
  * `description`, `isActive`: Tùy chọn.
* **Đầu ra (`FeeTypeResponse`):** Trả về đầy đủ `id`, `name`, `category`, `unitPrice`, `unit`, `description`, `isActive`.

### Luồng xử lý chi tiết trong `FeeTypeService`
1. **`getAll(category, activeOnly)` & `getById(id)`:** Truy vấn bảng `fee_types`. Tham số `activeOnly=true` thường được Frontend dùng để lấy các loại phí đang hoạt động hiển thị trong dropdown khi mở đợt thu mới.
2. **`create(request)`:** Chuyển đổi `FeeTypeRequest` thành Entity, kiểm tra tính hợp lệ của `category`, lưu vào bảng `fee_types` và trả về `FeeTypeResponse` (HTTP `201 Created`).
3. **`update(id, request)`:** Tìm loại phí theo `id`, cập nhật tên, nhóm phí, đơn giá mới, đơn vị tính, mô tả rồi lưu lại `fee_types`.
4. **`deactivate(id)` (Xóa mềm):** **Không xóa cứng** bản ghi khỏi bảng `fee_types` mà chỉ cập nhật `is_active = false`. Việc này đảm bảo các đợt thu cũ trong lịch sử không bị mất liên kết khóa ngoại (`fee_type_id`). Controller trả về HTTP `204 No Content`.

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

### Ràng buộc dữ liệu (`FeeCampaignRequest` & `FeeCampaignResponse`)
* **Đầu vào (`FeeCampaignRequest`):**
  * `feeTypeId`: Bắt buộc (`@NotNull`).
  * `title`: Bắt buộc (`@NotBlank`), tối đa 200 ký tự (VD: *"Phí quản lý Tháng 12/2026"*).
  * `billingMonth`: Giá trị từ `1` đến `12` (có thể `null` với quỹ tự nguyện thu theo năm/đợt).
  * `billingYear`: Bắt buộc (`@NotNull`), tối thiểu `2020`.
  * `startDate`: Bắt buộc (`@NotNull`).
  * `dueDate`: Hạn nộp (tùy chọn).
* **Đầu ra (`FeeCampaignResponse`):** Chứa `id`, `feeTypeId`, `feeTypeName`, `feeCategory`, `title`, `unitPrice`, `billingMonth`, `billingYear`, `startDate`, `dueDate`, `createdById`, `createdByName`, `createdAt`.

### Luồng xử lý chi tiết trong `FeeCampaignService`
1. **`create(request)` — Tạo đợt thu & Chốt đơn giá:**
   * Tìm loại phí theo `feeTypeId` trong bảng `fee_types`.
   * **Chốt cứng đơn giá (`unitPrice`):** Sao chép đơn giá hiện tại của `fee_types` lưu cố định vào đợt thu. Nhờ vậy, nếu sau này Admin thay đổi đơn giá gốc, các đợt thu cũ vẫn giữ nguyên mức giá tại thời điểm phát hành.
   * Lấy người dùng đang đăng nhập từ Security Context để gán `created_by` (liên kết `users`).
   * Lưu vào bảng `fee_campaigns` và trả về `FeeCampaignResponse` (HTTP `201 Created`).
2. **`generatePaymentsForCampaign(id)` — Sinh công nợ tự động (Cầu nối sang Flow 4):**
   * Đọc thông tin đợt thu theo `id` từ `fee_campaigns` (kèm nhóm phí và `unitPrice` đã chốt).
   * Truy vấn toàn bộ các căn hộ đang có người ở (`status = OCCUPIED`) từ bảng `apartments`.
   * Tính toán số tiền phải đóng (`amount_due`) cho từng căn hộ:
     * Phí dịch vụ / Phí quản lý: `area_m2` $\times$ `unitPrice`.
     * Phí gửi xe: Dựa theo số lượng phương tiện đang hoạt động của căn hộ trong bảng `vehicles`.
     * Quỹ tự nguyện: `amount_due = 0`.
   * Lưu các bản ghi công nợ mới vào bảng `payments` với trạng thái ban đầu `CHUA_NOP` (`amount_paid = 0`), đảm bảo không trùng lặp nhờ khóa duy nhất `(apartment_id, campaign_id)`.
3. **`getAll(year, month, feeTypeId)` & `getById(id)`:** Lọc danh sách hoặc xem chi tiết đợt thu.
4. **`update(id, request)`:** Cập nhật metadata (tiêu đề, kỳ thu, ngày bắt đầu, hạn nộp) của đợt thu.
5. **`delete(id)`:** Kiểm tra bảng `payments` trước khi xóa. **Chỉ cho phép xóa nếu đợt thu chưa phát sinh bất kỳ bản ghi công nợ hoặc giao dịch thanh toán nào**, sau đó trả HTTP `204 No Content`.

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
    FCS->>DB: SELECT apartments WHERE status = 'OCCUPIED'
    FCS->>DB: INSERT INTO payments (amount_due, status = 'CHUA_NOP')
    DB-->>FCS: Kết quả sinh công nợ
    FCS-->>FCC: Summary / List
    FCC-->>BQT: 200 OK
~~~