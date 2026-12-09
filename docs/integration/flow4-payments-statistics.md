# Flow 4: Ghi nhận Thu phí, Đóng góp tự nguyện & Thống kê

Tài liệu này mô tả chi tiết kiến trúc, danh sách API, ràng buộc dữ liệu (DTO) và luồng tương tác giữa các tầng (**Controller $\rightarrow$ Service $\rightarrow$ Database**) cho **Luồng 4** (và phần thống kê tích hợp trong `PaymentController`) của hệ thống **BlueMoon Fee Management**.

---

## 1. Tổng quan các file tham gia

| Tầng | Tên file | Đường dẫn / Vai trò chính |
| :--- | :--- | :--- |
| **Controller** | `PaymentController.java` | Cổng API gốc `/api`, xử lý các endpoint `/payments/**` và `/statistics/**`. |
| **DTO** | `PaymentRequest.java` | Kiểm tra dữ liệu đầu vào khi cán bộ ghi nhận thu tiền hoặc đóng góp. |
| **DTO** | `PaymentResponse.java` | Đóng gói thông tin chi tiết phiếu thu/công nợ trả về Frontend. |
| **DTO** | `DashboardStatisticResponse.java` | Đóng gói số liệu tổng quan căn hộ, nhân khẩu và tình hình thu phí cho Dashboard. |
| **DTO** | `ContributionStatisticResponse.java` | Đóng gói số liệu tổng hợp cho một đợt quỹ đóng góp tự nguyện. |
| **Service** | `PaymentService.java` | Xử lý tra cứu công nợ, ghi nhận thanh toán (đủ/một phần/tự nguyện) và tổng hợp thống kê. |
| **Database** | `payments`, `fee_campaigns`, `apartments`, `residents`, `users` | Các bảng dữ liệu liên quan trong `bluemoon_db`. |

---

## 2. Danh sách API (`/api/payments` & `/api/statistics`)

Tất cả các API trong `PaymentController` đều yêu cầu một trong 3 quyền: **`ADMIN`**, **`MANAGER`**, hoặc **`ACCOUNTANT`**.

| Method | Endpoint | Hàm Controller | Hàm Service được gọi | Mục đích |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/api/payments` | `getPayments(campaignId, apartmentId, status)` | `paymentService.getPayments(...)` | Lọc danh sách công nợ / phiếu thu theo đợt, căn hộ hoặc trạng thái. |
| `GET` | `/api/payments/{id}` | `getPaymentById(id)` | `paymentService.getPaymentById(id)` | Xem chi tiết 1 phiếu thu / biên lai theo ID. |
| `POST` | `/api/payments/pay` | `recordPayment(request)` | `paymentService.recordPayment(request)` | Ghi nhận nộp phí bắt buộc (đủ/một phần) hoặc đóng góp tự nguyện. |
| `GET` | `/api/statistics/dashboard` | `getDashboardStatistics()` | `paymentService.getDashboardStatistics()` | Lấy số liệu tổng quan cho trang chủ Dashboard. |
| `GET` | `/api/statistics/contributions/{campaignId}` | `getContributionStatistics(campaignId)` | `paymentService.getContributionStatistics(campaignId)` | Thống kê tổng tiền và danh sách hộ ủng hộ một quỹ tự nguyện. |

---

## 3. Ràng buộc dữ liệu (`PaymentRequest` & `PaymentResponse`)

### Đầu vào (`PaymentRequest`)
* `apartmentId`: Bắt buộc (`@NotNull`) — ID căn hộ thực hiện nộp tiền.
* `campaignId`: Bắt buộc (`@NotNull`) — ID đợt thu cần thanh toán/đóng góp.
* `amountPaid`: Bắt buộc (`@NotNull`), phải lớn hơn 0 (`@DecimalMin("0.01")`).
* `payerName`: Bắt buộc (`@NotBlank`), tối đa 100 ký tự — tên người trực tiếp nộp tiền.
* `note`: Ghi chú giao dịch (tùy chọn).

### Đầu ra (`PaymentResponse`)
Bao gồm đầy đủ thông tin để hiển thị bảng và in biên lai mà không cần gọi thêm API phụ:
* Thông tin định danh: `id`, `apartmentId`, `apartmentCode`, `campaignId`, `campaignTitle`.
* Thông tin tài chính: `amountDue`, `amountPaid`, `status` (`CHUA_NOP`, `NOP_MOT_PHAN`, `DA_NOP`).
* Thông tin giao dịch: `paymentDate`, `payerName`, `collectedById`, `collectedByName`, `note`.

---

## 4. Luồng xử lý chi tiết trong `PaymentService`

### 4.1. Tra cứu danh sách & Chi tiết phiếu thu
* **`getPayments(campaignId, apartmentId, status)`:**
  * Truy vấn bảng `payments` theo bộ lọc linh hoạt (xem tất cả hộ trong 1 đợt thu, xem lịch sử nộp tiền của 1 căn hộ, hoặc lọc riêng các hộ `CHUA_NOP` / `NOP_MOT_PHAN`).
  * Map dữ liệu liên kết từ `apartments` (`apartmentCode`), `fee_campaigns` (`campaignTitle`) và `users` (`collectedByName`) sang `List<PaymentResponse>`.
* **`getPaymentById(id)`:**
  * Lấy chi tiết một bản ghi thanh toán theo `id` từ bảng `payments` và trả về `PaymentResponse`.

### 4.2. Ghi nhận thu tiền & đóng góp (`recordPayment(request)`)
Đây là hàm nghiệp vụ trung tâm của Luồng 4, xử lý thống nhất cho cả 2 loại khoản thu:
1. Kiểm tra sự tồn tại của căn hộ (`apartments`) và đợt thu (`fee_campaigns`).
2. Lấy tài khoản cán bộ đang đăng nhập từ Security Context để ghi nhận vào cột `collected_by` (`users`).
3. **Trường hợp 1 — Phí bắt buộc (đã có bản ghi công nợ từ bước `generate-payments` ở Flow 3):**
   * Tìm bản ghi hiện có trong `payments` theo cặp duy nhất `(apartmentId, campaignId)`.
   * Cộng dồn số tiền mới nộp (`request.amountPaid`) vào `amount_paid` hiện tại (hỗ trợ nộp chia nhiều lần).
   * So sánh tổng `amount_paid` với `amount_due`:
     * Nếu `amount_paid >= amount_due` $\rightarrow$ cập nhật `status = DA_NOP`.
     * Nếu `amount_paid < amount_due` $\rightarrow$ cập nhật `status = NOP_MOT_PHAN`.
   * Cập nhật `payment_date`, `payer_name`, `collected_by`, `note` và lưu xuống DB.
4. **Trường hợp 2 — Quỹ đóng góp tự nguyện:**
   * Tìm bản ghi theo `(apartmentId, campaignId)`; nếu chưa tồn tại (do quỹ tự nguyện không bắt buộc sinh nợ trước) thì khởi tạo bản ghi mới trong `payments` với `amount_due = 0`.
   * Ghi nhận `amount_paid`, đặt `status = DA_NOP`, lưu `payment_date`, `payer_name`, `collected_by`, `note`.
5. Trả về `PaymentResponse` (HTTP `200 OK`) để Frontend cập nhật trạng thái ngay lập tức.

### 4.3. Tổng hợp số liệu thống kê
* **`getDashboardStatistics()`:** Tổng hợp số liệu từ `apartments`, `residents` và `payments` (tổng số căn hộ, nhân khẩu, tổng công nợ/tổng tiền đã thu) trả về `DashboardStatisticResponse`.
* **`getContributionStatistics(campaignId)`:** Lọc toàn bộ các khoản đóng góp thuộc `campaignId` trong bảng `payments`, tính tổng số tiền quyên góp được và thống kê các hộ tham gia, trả về `ContributionStatisticResponse`.

---

## 5. Sơ đồ luồng tương tác (Sequence Diagram)

~~~mermaid
sequenceDiagram
    actor BQT as Ban Quản Trị (Frontend)
    participant PC as PaymentController
    participant PS as PaymentService
    participant DB as MySQL (bluemoon_db)

    Note over BQT,DB: 1. Tra cứu danh sách hộ chưa nộp
    BQT->>PC: GET /api/payments?campaignId={id}&status=CHUA_NOP
    PC->>PS: getPayments(campaignId, null, "CHUA_NOP")
    PS->>DB: SELECT payments JOIN apartments, fee_campaigns, users
    DB-->>PS: Danh sách Payment
    PS-->>PC: List<PaymentResponse>
    PC-->>BQT: 200 OK

    Note over BQT,DB: 2. Ghi nhận thu phí / đóng góp
    BQT->>PC: POST /api/payments/pay (PaymentRequest)
    PC->>PS: recordPayment(request)
    PS->>DB: SELECT payment BY (apartment_id, campaign_id)
    PS->>PS: Cộng dồn amount_paid & xét trạng thái (DA_NOP / NOP_MOT_PHAN)
    PS->>DB: INSERT / UPDATE payments (kèm collected_by, payment_date)
    DB-->>PS: Payment đã cập nhật
    PS-->>PC: PaymentResponse
    PC-->>BQT: 200 OK

    Note over BQT,DB: 3. Xem thống kê Dashboard & Quỹ tự nguyện
    BQT->>PC: GET /api/statistics/dashboard
    PC->>PS: getDashboardStatistics()
    PS->>DB: Aggregate apartments, residents, payments
    PS-->>PC: DashboardStatisticResponse
    PC-->>BQT: 200 OK

    BQT->>PC: GET /api/statistics/contributions/{campaignId}
    PC->>PS: getContributionStatistics(campaignId)
    PS->>DB: Aggregate payments WHERE campaign_id = {campaignId}
    PS-->>PC: ContributionStatisticResponse
    PC-->>BQT: 200 OK
~~~