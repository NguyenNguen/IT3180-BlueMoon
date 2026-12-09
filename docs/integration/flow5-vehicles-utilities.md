# Luồng 5: Quản lý Phương tiện & Thu hộ Tiện ích — Hợp đồng API

Tất cả endpoint yêu cầu header `Authorization: Bearer <token>` từ `POST /api/auth/login`. Thiếu JWT hợp lệ trả `401`, thiếu vai trò trả `403`.

---

## 1. Quản lý Phương tiện (`/api/vehicles`)

### Phân quyền
- `GET /api/vehicles`, `GET /api/vehicles/{id}`: `ADMIN`, `MANAGER`, `ACCOUNTANT`
- `POST /api/vehicles`, `PUT /api/vehicles/{id}`: `ADMIN`, `MANAGER`, `ACCOUNTANT`
- `PATCH /api/vehicles/{id}/deactivate`, `DELETE /api/vehicles/{id}`: `ADMIN`, `MANAGER`

### Danh sách Endpoint
| Method & Path | Tham số / Payload | Kết quả & Lỗi nghiệp vụ |
| --- | --- | --- |
| `GET /api/vehicles` | Query tùy chọn: `apartmentId`, `apartmentCode`, `vehicleType` (`XE_MAY` \| `O_TO`), `status` (`ACTIVE` \| `INACTIVE`), `licensePlate` | `200` mảng `VehicleResponse`. `400` nếu `vehicleType` hoặc `status` không hợp lệ. |
| `GET /api/vehicles/{id}` | Path: `id` | `200` `VehicleResponse`. `404` không tìm thấy xe. |
| `POST /api/vehicles` | `apartmentId` (bắt buộc), `licensePlate` (bắt buộc, tối đa 20 ký tự), `vehicleType` (`XE_MAY` \| `O_TO`), tùy chọn `ownerName`, `registeredDate` (`YYYY-MM-DD`, mặc định hôm nay), `status` (mặc định `ACTIVE`) | `201` `VehicleResponse`. `400` căn hộ đang `VACANT`, ngày đăng ký tương lai hoặc dữ liệu sai; `404` thiếu căn hộ; `409` trùng biển số. |
| `PUT /api/vehicles/{id}` | Payload giống `POST` | `200` `VehicleResponse`. `400` kích hoạt/chuyển xe `ACTIVE` sang căn `VACANT` hoặc ngày tương lai; `404` thiếu xe/căn hộ; `409` trùng biển số. |
| `PATCH /api/vehicles/{id}/deactivate` | Không cần body | `200` `VehicleResponse` với `status = INACTIVE`. `400` xe đã `INACTIVE`; `404` thiếu xe. |
| `DELETE /api/vehicles/{id}` | Không cần body | `204 No Content` (soft-deactivate sang `INACTIVE` để giữ lịch sử tính phí). `404` thiếu xe. |

### Ví dụ Payload & Response
```json
// POST /api/vehicles
{
  "apartmentId": 3,
  "licensePlate": "30K-112.23",
  "vehicleType": "O_TO",
  "ownerName": "Trần Văn Nam",
  "registeredDate": "2026-12-01",
  "status": "ACTIVE"
}
```

```json
// Response (201 Created)
{
  "id": 10,
  "apartmentId": 3,
  "apartmentCode": "P1002",
  "licensePlate": "30K-112.23",
  "vehicleType": "O_TO",
  "ownerName": "Trần Văn Nam",
  "registeredDate": "2026-12-01",
  "status": "ACTIVE"
}
```

> **Liên kết Luồng 3:** Khi gọi `POST /api/fee-campaigns/{id}/generate-payments` cho loại phí có `category = GUI_XE`, hệ thống tự động đếm số xe có `status = ACTIVE` theo `XE_MAY` / `O_TO` của từng căn hộ.

---

## 2. Thu hộ Điện, Nước, Internet (`/api/utility-bills`)

### Phân quyền
- `GET`, `POST`, `POST /batch`, `PUT`, `PUT /{id}/pay`: `ADMIN`, `MANAGER`, `ACCOUNTANT`
- `DELETE /api/utility-bills/{id}`: `ADMIN`, `MANAGER`

### Danh sách Endpoint
| Method & Path | Tham số / Payload | Kết quả & Lỗi nghiệp vụ |
| --- | --- | --- |
| `GET /api/utility-bills` | Query tùy chọn: `apartmentId`, `apartmentCode`, `utilityType` (`DIEN` \| `NUOC` \| `INTERNET`), `month` (1–12), `year` (2000–2100), `status` (`CHUA_NOP` \| `DA_NOP`) | `200` mảng `UtilityBillResponse`. `400` tham số lọc không hợp lệ. |
| `GET /api/utility-bills/{id}` | Path: `id` | `200` `UtilityBillResponse`. `404` không tìm thấy hóa đơn. |
| `POST /api/utility-bills` | `apartmentId`, `utilityType`, `billingMonth` (1–12), `billingYear` (2000–2100), `amount` (> 0), tùy chọn `status` (mặc định `CHUA_NOP`), `paymentDate` | `201` `UtilityBillResponse`. `400` dữ liệu sai; `404` thiếu căn hộ; `409` trùng `(apartmentId, utilityType, billingMonth, billingYear)`. |
| `POST /api/utility-bills/batch` | Mảng JSON các `UtilityBillRequest` (tối thiểu 1 phần tử) | `201` mảng `UtilityBillResponse`. Toàn bộ batch rollback nếu có 1 dòng trùng (`409`) hoặc lỗi (`400`/`404`). |
| `PUT /api/utility-bills/{id}` | Payload giống `POST` | `200` `UtilityBillResponse`. `400` nếu hóa đơn đã `DA_NOP`; `404` thiếu hóa đơn/căn hộ; `409` trùng kỳ hóa đơn. |
| `PUT /api/utility-bills/{id}/pay` | Không cần body | `200` `UtilityBillResponse` (`status = DA_NOP`, tự gán `paymentDate = NOW()`). `400` nếu hóa đơn đã thanh toán; `404` thiếu hóa đơn. |
| `DELETE /api/utility-bills/{id}` | Không cần body | `204 No Content`. `400` nếu hóa đơn đã `DA_NOP`; `404` thiếu hóa đơn. |

### Ví dụ Payload & Response
```json
// POST /api/utility-bills
{
  "apartmentId": 3,
  "utilityType": "DIEN",
  "billingMonth": 12,
  "billingYear": 2026,
  "amount": 1250000,
  "status": "CHUA_NOP"
}
```

```json
// Response sau PUT /api/utility-bills/{id}/pay (200 OK)
{
  "id": 7,
  "apartmentId": 3,
  "apartmentCode": "P1002",
  "ownerName": "Trần Văn Nam",
  "utilityType": "DIEN",
  "billingMonth": 12,
  "billingYear": 2026,
  "amount": 1250000.00,
  "status": "DA_NOP",
  "paymentDate": "2026-12-09T14:30:00"
}
```
