# Luồng 4 | Ghi nhận thu phí và đóng góp tự nguyện

Luồng 4 ghi nhận thu phí và đóng góp tự nguyện trên bản ghi theo cặp căn hộ–đợt thu. `StatisticController` dùng các số liệu này để phục vụ báo cáo. Xem bộ lọc, cách tính và phạm vi của toàn bộ `/api/statistics/**` trong [hợp đồng luồng 6](flow6-statistics.md).

---

## 1. Tổng quan các file tham gia

| Tầng | Tên file | Đường dẫn / Vai trò chính |
| :--- | :--- | :--- |
| **Controller** | `PaymentController.java` | Cổng API `/api/payments/**`. |
| **DTO** | `PaymentRequest.java` | Kiểm tra dữ liệu đầu vào khi cán bộ ghi nhận thu tiền hoặc đóng góp. |
| **DTO** | `PaymentResponse.java` | Chi tiết công nợ và tổng tiền đã thu của căn–đợt. |
| **Service** | `PaymentService.java` | Tra cứu công nợ và ghi nhận thanh toán đủ, một phần hoặc đóng góp tự nguyện. |
| **Database** | `payments`, `fee_campaigns`, `apartments`, `users` | Các bảng dữ liệu liên quan trong `bluemoon_db`. |

---

## 2. Danh sách API

Tất cả các API trong `PaymentController` đều yêu cầu một trong 3 quyền: **`ADMIN`**, **`MANAGER`**, hoặc **`ACCOUNTANT`**.

| Method | Endpoint | Hàm Controller | Hàm Service được gọi | Mục đích |
| :--- | :--- | :--- | :--- | :--- |
| `GET` | `/api/payments` | `getPayments(campaignId, apartmentId, status)` | `paymentService.getPayments(...)` | Lọc danh sách công nợ và số tiền đã thu theo đợt, căn hộ và trạng thái. |
| `GET` | `/api/payments/{id}` | `getPaymentById(id)` | `paymentService.getPaymentById(id)` | Xem chi tiết bản ghi căn–đợt theo ID. |
| `POST` | `/api/payments/pay` | `recordPayment(request)` | `paymentService.recordPayment(request)` | Ghi nhận nộp phí bắt buộc (đủ/một phần) hoặc đóng góp tự nguyện. |

`GET /api/payments` áp dụng từng bộ lọc độc lập hoặc kết hợp bằng AND. `campaignId` và `apartmentId` là ID dương. `status` nhận `CHUA_NOP`, `NOP_MOT_PHAN` hoặc `DA_NOP` và chuẩn hóa hoa/thường. Giá trị sai kiểu, ID không dương hoặc mã trạng thái sai trả `400`. Tổ hợp hợp lệ không có bản ghi trả `200` với `[]`.

---

## 3. Ràng buộc dữ liệu (`PaymentRequest` & `PaymentResponse`)

### Đầu vào (`PaymentRequest`)
* `apartmentId`: Bắt buộc (`@NotNull`) — ID căn hộ thực hiện nộp tiền.
* `campaignId`: Bắt buộc (`@NotNull`) — ID đợt thu cần thanh toán/đóng góp.
* `amountPaid`: Số tiền của lượt nộp, bắt buộc, từ 0,01 đến 9.999.999.999,99 với tối đa hai chữ số thập phân. Giá trị sai phạm vi hoặc số lẻ vượt độ chính xác trả `400`.
* `payerName`: Bắt buộc (`@NotBlank`), tối đa 100 ký tự — tên người trực tiếp nộp tiền.
* `note`: Ghi chú giao dịch (tùy chọn).

### Đầu ra (`PaymentResponse`)
Trả số liệu theo cặp căn–đợt, gồm các trường sau.
* Thông tin định danh: `id`, `apartmentId`, `apartmentCode`, `campaignId`, `campaignTitle`.
* Thông tin tài chính: `amountDue`, `amountPaid`, `status` (`CHUA_NOP`, `NOP_MOT_PHAN`, `DA_NOP`).
* Thông tin lượt ghi nhận mới nhất gồm `paymentDate`, `payerName`, `collectedById`, `collectedByName`. `note` là chuỗi ghi chú tích lũy nếu các lượt được ghi qua API này.

---

## 4. Luồng xử lý chi tiết trong `PaymentService`

### 4.1. Tra cứu danh sách và chi tiết căn–đợt
* **`getPayments(campaignId, apartmentId, status)`:**
  * Truy vấn bảng `payments` theo các bộ lọc, ví dụ xem mọi đợt của một căn hoặc các căn còn thiếu tiền trong một đợt.
  * Map dữ liệu liên kết từ `apartments` (`apartmentCode`), `fee_campaigns` (`campaignTitle`) và `users` (`collectedByName`) sang `List<PaymentResponse>`.
* **`getPaymentById(id)`:**
  * Lấy chi tiết bản ghi tổng hợp theo `id`. ID không tồn tại trả `404`.

### 4.2. Ghi nhận thu tiền & đóng góp (`recordPayment(request)`)
Đây là hàm nghiệp vụ trung tâm của Luồng 4, xử lý thống nhất cho cả 2 loại khoản thu:
1. Kiểm tra căn hộ và đợt thu, trả `404` nếu thiếu. Giữ khóa đợt trong lúc ghi nhận và khóa căn trước khi đọc tổng đã nộp. Cách này bảo toàn các lượt ghi đồng thời, kể cả khi lượt đầu mới tạo bản ghi đóng góp.
2. Lấy tài khoản cán bộ đang đăng nhập từ Security Context để ghi nhận vào cột `collected_by` (`users`).
3. **Trường hợp 1 — Phí bắt buộc (đã có bản ghi công nợ từ bước `generate-payments` ở Flow 3):**
   * Tìm bản ghi hiện có trong `payments` theo cặp duy nhất `(apartmentId, campaignId)`.
   * Cộng dồn số tiền mới nộp (`request.amountPaid`) vào `amount_paid` hiện tại (hỗ trợ nộp chia nhiều lần).
   * So sánh tổng `amount_paid` với `amount_due`:
     * Nếu `amount_paid = amount_due` $\rightarrow$ cập nhật `status = DA_NOP`.
     * Nếu `amount_paid < amount_due` $\rightarrow$ cập nhật `status = NOP_MOT_PHAN`.
   * Thiếu dòng công nợ trả `404`. Khoản mới vượt số dư hoặc dòng đã `DA_NOP` trả `400`. Số dư giữ nguyên sau các lượt bị từ chối.
4. **Trường hợp 2 — Quỹ đóng góp tự nguyện:**
   * Tìm bản ghi theo `(apartmentId, campaignId)`; nếu chưa tồn tại (do quỹ tự nguyện không bắt buộc sinh nợ trước) thì khởi tạo bản ghi mới trong `payments` với `amount_due = 0`.
   * Cộng tiền vào cùng bản ghi và đặt `status = DA_NOP`. Nếu tổng mới vượt giới hạn lưu trữ, trả `400` và giữ tổng đã thu.
5. Trả về `PaymentResponse` (HTTP `200 OK`) để Frontend cập nhật trạng thái ngay lập tức.

Mỗi yêu cầu `POST /api/payments/pay` được chấp nhận là một lượt thu mới. Hai lượt đóng góp cùng số tiền vẫn cộng cả hai. Khi mất phản hồi, tra cứu tổng hiện tại trước khi gửi lại thao tác thu. Quy tắc này khác với thao tác sinh nợ, vốn bỏ qua căn–đợt đã có dòng.

### 4.3. Biên lai từng lần nộp

Ví dụ một căn nợ 540.000 và nộp lần lượt 300.000 rồi 240.000. `GET /api/payments/{id}` vẫn dùng cùng ID căn–đợt, trả `amountPaid = 540000`, `status = DA_NOP`, thông tin người nộp, người thu và thời điểm của lượt thứ hai. `note` có thể chứa mô tả của cả hai lượt. Mô hình hiện tại thiếu ID riêng, thời điểm đầy đủ và người thu cho từng lượt cũ, nên dữ liệu hiện có chỉ đáp ứng tra cứu tổng căn–đợt.

Quyết định về in lại từng lần nộp vẫn mở. Tài liệu ban đầu gọi route chi tiết là phiếu thu/biên lai. Bản frontend thử nghiệm có nút xuất phiếu theo từng giao dịch dùng dữ liệu mock. Cần chốt yêu cầu và định danh biên lai trước khi mở API giao dịch riêng. [Màn hình Payments thử nghiệm](https://github.com/NguyenNguen/IT3180-BlueMoon/blob/e11df66d431799647f8e4a83355a05a315f23dbf/frontend/src/pages/PaymentsPage.jsx)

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
    PS->>DB: Khóa đợt thu và căn hộ
    PS->>DB: SELECT payment BY (apartment_id, campaign_id)
    PS->>PS: Cộng dồn amount_paid & xét trạng thái (DA_NOP / NOP_MOT_PHAN)
    PS->>DB: INSERT / UPDATE payments (kèm collected_by, payment_date)
    DB-->>PS: Payment đã cập nhật
    PS-->>PC: PaymentResponse
    PC-->>BQT: 200 OK
~~~

## Kiểm thử tích hợp

Nạp schema và seed hiện hành vào [DB fixture MySQL riêng](flow2-residency.md#chạy-kiểm-thử) rồi đặt `BLUEMOON_FLOW_TEST_DB` bằng tên DB fixture. Chạy từ `backend`.

~~~powershell
.\mvnw.cmd --batch-mode --no-transfer-progress clean '-Dtest=FeeManagementFlowTests,PaymentFlowTests,ResidencyFeePaymentHttpTests' test
~~~
