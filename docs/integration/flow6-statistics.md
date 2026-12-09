# Luồng 6: Tra cứu & Thống kê — Hợp đồng API

Tất cả endpoint dưới `/api/statistics` yêu cầu header `Authorization: Bearer <token>` với vai trò `ADMIN`, `MANAGER`, hoặc `ACCOUNTANT`. Thiếu JWT hợp lệ trả `401`, sai vai trò trả `403`.

---

## Danh sách Endpoint

| Method & Path | Tham số Query | Mục đích & Kết quả |
| --- | --- | --- |
| `GET /api/statistics/dashboard` | `month` (1–12), `year` (2000–2100) tùy chọn | `200` `DashboardStatisticResponse`. Không truyền tham số → tổng toàn cục ở `totalAmountDue`/`totalAmountPaid`/`unpaidPaymentCount` và số liệu tháng hiện tại ở `currentMonth*`. Truyền `month` phải kèm `year` (`400` nếu thiếu `year`). |
| `GET /api/statistics/debts` | `campaignId`, `month`, `year`, `status` (`CHUA_NOP` \| `NOP_MOT_PHAN` \| `DA_NOP` \| `UNPAID`), `apartmentCode` tùy chọn | `200` `DebtStatisticResponse` tách `completedItems` và `debtItems` (chỉ gồm phí bắt buộc & gửi xe, loại trừ `TU_NGUYEN`). `400` nếu trỏ vào đợt thu tự nguyện; `404` nếu thiếu `campaignId`. |
| `GET /api/statistics/contributions` | `year` tùy chọn | `200` mảng `ContributionStatisticResponse` cho toàn bộ các đợt quyên góp tự nguyện. |
| `GET /api/statistics/contributions/{campaignId}` | Path: `campaignId` | `200` `ContributionStatisticResponse` kèm mảng `details` chi tiết từng hộ đóng góp. `400` nếu đợt thu không thuộc nhóm `TU_NGUYEN`; `404` nếu thiếu đợt thu. |
| `GET /api/statistics/utilities` | `month`, `year`, `utilityType` (`DIEN` \| `NUOC` \| `INTERNET`), `status` (`CHUA_NOP` \| `DA_NOP`) tùy chọn | `200` `UtilityStatisticResponse` gồm tổng hợp, phân tích theo từng loại (`byType`) và danh sách chi tiết (`items`). |
| `GET /api/statistics/apartments/{apartmentId}` | Path: `apartmentId` | `200` `ApartmentFinancialSummaryResponse` gồm số xe đang gửi, các khoản phí bắt buộc/gửi xe còn nợ, hóa đơn tiện ích chưa nộp và lịch sử đóng góp tự nguyện của căn hộ. `404` nếu thiếu căn hộ. |

---

## Ví dụ Response

### 1. `GET /api/statistics/dashboard`
```json
{
  "totalApartments": 6,
  "occupiedApartments": 5,
  "vacantApartments": 1,
  "totalResidents": 12,
  "activeResidents": 11,
  "permanentResidents": 9,
  "temporaryResidents": 1,
  "absentResidents": 1,
  "totalVehicles": 9,
  "activeVehicles": 8,
  "motorbikeCount": 6,
  "carCount": 2,
  "billingMonth": 12,
  "billingYear": 2026,
  "totalAmountDue": 7257500.00,
  "totalAmountPaid": 6235500.00,
  "unpaidPaymentCount": 6,
  "currentMonthAmountDue": 7257500.00,
  "currentMonthAmountPaid": 4885500.00,
  "currentMonthUnpaidCount": 6,
  "utilityTotalAmount": 7765000.00,
  "utilityPaidAmount": 5435000.00,
  "utilityUnpaidAmount": 2330000.00,
  "utilityUnpaidCount": 5
}
```

### 2. `GET /api/statistics/debts?month=12&year=2026`
```json
{
  "totalRecords": 17,
  "paidCount": 11,
  "partialCount": 1,
  "unpaidCount": 5,
  "totalAmountDue": 7257500.00,
  "totalAmountPaid": 4885500.00,
  "totalRemaining": 2372000.00,
  "collectionRate": 67.32,
  "completedItems": [ ... ],
  "debtItems": [
    {
      "paymentId": 3,
      "apartmentId": 3,
      "apartmentCode": "P1002",
      "ownerName": "Trần Văn Nam",
      "ownerPhone": "0912000103",
      "campaignId": 1,
      "campaignTitle": "Phí dịch vụ Tháng 12/2026",
      "feeCategory": "BAT_BUOC",
      "billingMonth": 12,
      "billingYear": 2026,
      "dueDate": "2026-12-15",
      "amountDue": 540000.00,
      "amountPaid": 300000.00,
      "amountRemaining": 240000.00,
      "status": "NOP_MOT_PHAN",
      "paymentDate": "2026-12-05T10:00:00",
      "payerName": "Trần Văn Nam"
    }
  ]
}
```

### 3. `GET /api/statistics/contributions/3`
```json
{
  "campaignId": 3,
  "campaignTitle": "Đợt quyên góp Quỹ vì người nghèo Năm 2026",
  "participatingApartments": 3,
  "totalCollected": 800000.00,
  "billingYear": 2026,
  "startDate": "2026-11-15",
  "dueDate": "2026-12-31",
  "details": [
    {
      "paymentId": 13,
      "apartmentId": 6,
      "apartmentCode": "PH3001",
      "ownerName": "Đỗ Quốc Khánh",
      "amountPaid": 500000.00,
      "payerName": "Đỗ Quốc Khánh",
      "paymentDate": "2026-12-01T08:50:00",
      "collectedByName": "Trần Thị Bình",
      "note": "Ủng hộ quỹ tự nguyện"
    }
  ]
}
```
