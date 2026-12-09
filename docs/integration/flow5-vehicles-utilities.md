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
| `PUT /api/vehicles/{id}` | Payload giống `POST`. Bỏ `status` hoặc `registeredDate` để giữ giá trị hiện tại | `200` `VehicleResponse`. `400` chuyển xe `ACTIVE` sang căn `VACANT`, kích hoạt tại căn trống hoặc dùng ngày tương lai. `403` nếu `ACCOUNTANT` chuyển xe đang `ACTIVE` thành `INACTIVE`. `404` thiếu xe/căn hộ. `409` trùng biển số. |
| `PATCH /api/vehicles/{id}/deactivate` | Không cần body | `200` `VehicleResponse` với `status = INACTIVE`. `400` xe đã `INACTIVE`; `404` thiếu xe. |
| `DELETE /api/vehicles/{id}` | Không cần body | `204 No Content`. Giữ bản ghi và đặt `INACTIVE`, kể cả khi xe đã ở trạng thái này. `404` thiếu xe. |

Biển số được cắt khoảng trắng đầu/cuối, viết hoa và giữ duy nhất giữa các bản ghi. Sau khi ngừng gửi, `GET /api/vehicles/{id}` vẫn trả cùng ID và `status=INACTIVE`. Thao tác sửa và ngừng gửi khóa cùng bản ghi xe. Quyền ngừng gửi thuộc `ADMIN` và `MANAGER` trên cả ba đường `PUT`, `PATCH /deactivate` và `DELETE`.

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

### Từ đăng ký xe đến công nợ gửi xe

`Vehicle.vehicleType` ghi nhóm xe đã đăng ký. Loại phí `GUI_XE` lưu `parkingVehicleType` bằng `XE_MAY` hoặc `O_TO`. Khi sinh nợ, Luồng 3 đếm xe `ACTIVE` cùng nhóm ở từng căn `OCCUPIED` và nhân với đơn giá đã chốt của đợt. Đổi tên hiển thị của loại phí giữ nguyên nhóm xe. Dòng công nợ đã lập giữ nguyên căn, số tiền và trạng thái khi xe ngừng gửi hoặc khi chạy lại. [Hợp đồng luồng 3](flow3-fee-types-campaigns.md)

DB mới dùng schema và seed hiện hành. Nâng cấp DB hiện hữu bằng [004](../../database/migrations/004_parking_vehicle_type.sql) trong cửa sổ dừng ghi trước khi chạy backend mới. Migration dùng nhãn cũ có đúng một dấu hiệu rõ ràng về nhóm xe để điền dữ liệu, giữ nguyên giá trị đã ghi và liệt kê ID loại phí còn `NULL` cùng số đợt liên quan. Ví dụ `Phí gửi xe` hoặc nhãn chứa cả hai nhóm cần đối soát. `GET /api/fee-types/{id}` hiển thị `parkingVehicleType: null` trên loại `GUI_XE` chưa xác định. Tạo đợt hoặc sinh công nợ cho loại này trả `409`. Sau khi xác minh cả các khoản đã lập, `ADMIN` có thể bổ sung phân loại bằng `PUT /api/fee-types/{id}`.

### Kỳ lập sau thời điểm ngừng gửi

Ví dụ xe đã ngừng gửi trong tháng 12, đến tháng 1 mới lập đợt cho tháng 11. Hiện tại xe đó ở trạng thái `INACTIVE` lúc chạy sinh nợ nên API bỏ xe khỏi số lượng của đợt tháng 11. Bản ghi xe chỉ có ngày đăng ký và trạng thái hiện tại. Hợp đồng D4 ở PR #11 vẫn để nhóm thu phí xác định mốc tính. Cần chốt ngày chụp trạng thái hoặc cách tính theo số ngày gửi, cùng cách gán phí khi xe đổi căn trong kỳ. [PR #11](https://github.com/NguyenNguen/IT3180-BlueMoon/pull/11)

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
| `POST /api/utility-bills` | `apartmentId`, `utilityType`, `billingMonth` (1–12), `billingYear` (2000–2100), `amount` từ 0,01 đến 9.999.999.999,99 với tối đa hai chữ số lẻ. Tùy chọn `status` (mặc định `CHUA_NOP`), `paymentDate` | `201` `UtilityBillResponse`. `400` dữ liệu sai. `404` thiếu căn hộ. `409` trùng `(apartmentId, utilityType, billingMonth, billingYear)`. |
| `POST /api/utility-bills/batch` | Mảng JSON các `UtilityBillRequest`, tối thiểu một dòng, mỗi dòng là object hợp lệ | `201` mảng `UtilityBillResponse`. Dòng null hoặc sai dữ liệu trả `400`, thiếu căn hộ trả `404`, trùng trong lô hoặc với DB trả `409`. Chỉ ghi khi cả lô hợp lệ. |
| `PUT /api/utility-bills/{id}` | Payload giống `POST` | `200` `UtilityBillResponse`. `400` nếu hóa đơn đã `DA_NOP`; `404` thiếu hóa đơn/căn hộ; `409` trùng kỳ hóa đơn. |
| `PUT /api/utility-bills/{id}/pay` | Không cần body | `200` `UtilityBillResponse` với `status = DA_NOP` và thời điểm ghi nhận trên backend, chính xác đến giây. `400` nếu hóa đơn đã thanh toán. `404` thiếu hóa đơn. |
| `DELETE /api/utility-bills/{id}` | Không cần body | `204 No Content`. `400` nếu hóa đơn đã `DA_NOP`; `404` thiếu hóa đơn. |

Khóa duy nhất giữ tối đa một hóa đơn cho mỗi bộ căn–loại–tháng–năm. Sửa, thanh toán và xóa khóa cùng dòng hóa đơn rồi mới kiểm tra trạng thái. Khi nhiều yêu cầu thanh toán cùng đến, chỉ lượt đầu có thể thành công. Sau khi `DA_NOP` được ghi, sửa và xóa trả `400`, giữ nguyên hóa đơn đã thanh toán. `paymentDate` của hóa đơn đã nộp được lưu đến giây.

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

## Chạy kiểm thử

Nạp schema và seed hiện hành vào [MySQL fixture biệt lập](residency-flow.md#chạy-kiểm-thử) và đặt `BLUEMOON_FLOW_TEST_DB` bằng tên fixture. Chạy từ `backend`.

~~~powershell
.\mvnw.cmd --batch-mode --no-transfer-progress clean '-Dtest=VehicleFlowTests,VehicleServiceTests,UtilityBillFlowTests,UtilityBillServiceTests,UtilityBillConcurrencyHttpTests,FeeManagementFlowTests,PaymentFlowTests,Flows234HttpTests' test
~~~
