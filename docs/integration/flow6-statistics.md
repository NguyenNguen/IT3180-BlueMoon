# Luồng 6 | Hợp đồng API thống kê

Cả sáu endpoint do `StatisticController` phục vụ dưới `/api/statistics`. Gửi `Authorization: Bearer <token>` với vai trò `ADMIN`, `MANAGER` hoặc `ACCOUNTANT`; thống kê chỉ đọc nên cả ba vai trò đều xem được. Thiếu JWT hợp lệ trả `401`. Vai trò ngoài danh sách trả `403`.

## Endpoint và bộ lọc

| Endpoint | Bộ lọc và lỗi nghiệp vụ |
| --- | --- |
| `GET /api/statistics/dashboard` | `year`, `month` tùy chọn. Truyền tháng phải kèm năm, thiếu năm trả `400`. Chỉ lọc số tiền và hóa đơn theo kỳ. |
| `GET /api/statistics/debts` | `campaignId`, `year`, `month`, `status`, `apartmentCode` tùy chọn, kết hợp bằng AND. Tháng đứng riêng lọc qua các năm. `apartmentCode` so khớp toàn mã, không phân biệt hoa/thường. Trạng thái nhận `CHUA_NOP`, `NOP_MOT_PHAN`, `DA_NOP` hoặc `UNPAID` để lấy các dòng chưa tất toán. Nếu gửi `campaignId`, ID không tồn tại trả `404` và đợt ngoài `BAT_BUOC`, `GUI_XE` trả `400`. |
| `GET /api/statistics/contributions` | `year` tùy chọn. Trả các đợt `TU_NGUYEN` trong phạm vi lọc, gồm cả đợt chưa có hộ đóng góp. |
| `GET /api/statistics/contributions/{campaignId}` | Trả tổng và chi tiết của một đợt `TU_NGUYEN`. ID không tồn tại trả `404`. Đợt thuộc nhóm khác trả `400`. |
| `GET /api/statistics/utilities` | `year`, `month`, `utilityType` và `status` tùy chọn, kết hợp bằng AND. Tháng đứng riêng lọc qua các năm. Loại nhận `DIEN`, `NUOC`, `INTERNET`. Trạng thái nhận `CHUA_NOP` hoặc `DA_NOP`. |
| `GET /api/statistics/apartments/{apartmentId}` | Tổng hợp cho một căn, qua tất cả các kỳ. ID căn không tồn tại trả `404`. |

`month` nhận 1–12, `year` nhận 2000–2100. Kỳ, loại hoặc trạng thái sai trả `400`. Mã trạng thái và loại tiện ích được chuẩn hóa hoa/thường. Bộ lọc kỳ dùng kỳ ghi trên đợt thu hoặc hóa đơn. Số tiền và trạng thái trả về là giá trị lưu tại lúc đọc báo cáo, kể cả khi lọc kỳ cũ.

## Dashboard

| Chỉ tiêu | Nguồn và thời điểm tính | Bộ lọc và cách đối chiếu |
| --- | --- | --- |
| `totalApartments`, `occupiedApartments`, `vacantApartments` | Đếm dòng `apartments`, trong đó hai trường sau đếm trạng thái hiện tại `OCCUPIED`, `VACANT` | Toàn hệ thống ở thời điểm đọc. Đối chiếu tổng số căn và số dòng theo từng trạng thái. |
| `totalResidents`, `permanentResidents`, `temporaryResidents` | Đếm toàn bộ `residents` và đếm hồ sơ mang trạng thái `THUONG_TRU`, `TAM_TRU` tương ứng | Toàn hệ thống ở thời điểm đọc. Đối chiếu trực tiếp theo trạng thái hồ sơ, gồm cả người thuộc hai nhóm đang có đợt tạm vắng. |
| `activeResidents` | Đếm hồ sơ mang `THUONG_TRU`, `TAM_TRU` hoặc trạng thái `TAM_VANG` từ dữ liệu legacy | Toàn hệ thống ở thời điểm đọc. Cộng số hồ sơ của ba trạng thái rời nhau. Người tạm vắng qua API luồng 2 giữ loại cư trú gốc và vẫn chỉ đóng góp một hồ sơ vào tổng này. |
| `absentResidents` | Đếm ID cư dân khác nhau từ `residency_absences`, log đi/về hoặc kết thúc được liên kết, và kỳ thuộc đúng căn trong `residency_memberships` | Dùng ngày hiện tại theo múi giờ của tiến trình backend. Đối chiếu với `absent` của `ResidencyEventService.getPresence(apartmentId, date)` theo cùng ngày, trên các căn có dữ liệu xác minh được. |
| `totalVehicles`, `activeVehicles`, `motorbikeCount`, `carCount` | `vehicles`, lần lượt là mọi xe, xe `ACTIVE`, xe máy `ACTIVE` và ô tô `ACTIVE` | Trạng thái lúc đọc. Đối chiếu danh sách xe toàn hệ thống và theo từng nhóm, kể cả xe ngừng gửi trong tổng số xe. |
| `billingMonth`, `billingYear` | Kỳ đích dùng cho `currentMonth*` | Dùng tháng và năm đã truyền. Nếu chỉ truyền năm, dùng số tháng hiện tại trong năm đã chọn. Nếu bỏ cả hai, dùng tháng và năm hiện tại. |
| `totalAmountDue`, `totalAmountPaid`, `unpaidPaymentCount` | Dòng `payments` theo kỳ trong `fee_campaigns`. Cộng `amountDue` và `amountPaid`, gồm cả tiền tự nguyện trong số đã thu. Đếm dòng chưa tất toán | Bỏ kỳ thì lấy toàn bộ đợt. Chỉ truyền năm thì lấy mọi đợt của năm, gồm đợt không có tháng. Đối chiếu với `GET /api/payments` của các đợt thuộc phạm vi đó. |
| `currentMonthAmountDue`, `currentMonthAmountPaid`, `currentMonthUnpaidCount` | Cùng cách tính với các tổng tiền ở trên | Chỉ các đợt đúng cả tháng và năm đích. Đợt theo năm không có tháng chỉ thuộc tổng năm hoặc tổng toàn hệ thống. |
| `utilityTotalAmount`, `utilityPaidAmount`, `utilityUnpaidAmount`, `utilityUnpaidCount` | `utility_bills`. Tổng mọi hóa đơn, tiền của hóa đơn `DA_NOP`, tiền của hóa đơn `CHUA_NOP` và số dòng chưa xác nhận thanh toán | Dùng cùng phạm vi `year`/`month` với các tổng `payments`. Đối chiếu với `/utilities` cùng kỳ trước khi lọc riêng loại hoặc trạng thái. |

### Ngày hiệu lực của tạm vắng

Ngày đi được tính vắng. Ngày quay về thực tế hoặc ngày kết thúc kỳ được tính từ đầu ngày và nằm ngoài khoảng vắng. Ví dụ đi ngày 10, về ngày 15 thì ngày 10–14 tính vắng, ngày 15 tính có mặt nếu cư dân còn thuộc căn. Sự kiện đã nhập nhưng có hiệu lực tương lai được áp dụng từ ngày hiệu lực. Ngày về dự kiến chỉ để tham khảo.

Dashboard đếm các kỳ đã xác minh và giữ một lần đếm cho mỗi cư dân. Hồ sơ legacy mang `TAM_VANG` vẫn thuộc `activeResidents`, nhưng log thiếu căn hoặc thiếu liên kết xác minh chưa đóng góp vào `absentResidents`. Luồng 2 trả xung đột khi dữ liệu cũ làm hiện diện theo căn không xác định được. Dùng báo cáo đối soát để xác minh thay vì suy ngày về từ ngày dự kiến hoặc `end_date` cũ. [Quy ước hiện diện và đối soát luồng 2](flow2-residency.md#hợp-đồng-be2-và-be3)

## Công nợ và đóng góp

| Chỉ tiêu | Nguồn, thời điểm và cách đối chiếu |
| --- | --- |
| Công nợ `completedItems`, `debtItems` | Đọc `payments` có nhóm phí `BAT_BUOC` hoặc `GUI_XE` tại lúc đọc, theo các bộ lọc của endpoint. `completedItems` gồm dòng `DA_NOP`. `debtItems` gồm dòng chưa tất toán. Hóa đơn tiện ích và phí `TIEN_ICH` không thuộc báo cáo này. Khoản tự nguyện xem ở `/contributions`. |
| Công nợ `totalRecords`, `paidCount`, `partialCount`, `unpaidCount` | `totalRecords` là số dòng của cả hai danh sách. Đếm từng trạng thái từ chính các dòng đã lọc. |
| Công nợ `totalAmountDue`, `totalAmountPaid`, `totalRemaining`, `collectionRate` | Cộng `amountDue`, `amountPaid` và `amountRemaining` trên cả hai danh sách. Mỗi số còn thiếu bằng `max(amountDue - amountPaid, 0)`. Tỷ lệ bằng `100 × totalAmountPaid / totalAmountDue`, làm tròn hai chữ số theo `HALF_UP`; khi tổng phải thu bằng 0 thì trả 0. |
| Đóng góp `participatingApartments`, `totalCollected`, `details` | Từ `payments` của từng đợt `TU_NGUYEN` tại lúc đọc. Một dòng theo khóa duy nhất căn–đợt. Số hộ bằng số dòng `details`; tổng bằng tổng `details[].amountPaid`. `/contributions?year=...` dùng năm của đợt và trả cùng tổng, chi tiết như route một đợt. Các trường người nộp, thời gian và người thu là thông tin lượt gần nhất theo [hợp đồng luồng 4](flow4-payments-statistics.md). |

## Tiện ích và tổng hợp theo căn

| Chỉ tiêu | Nguồn, thời điểm và cách đối chiếu |
| --- | --- |
| Tiện ích `items`, `totalBills`, `paidBills`, `unpaidBills` | Đọc `utility_bills` theo kỳ, loại và trạng thái đã chọn. Kiểm tra `totalBills = items.length`, số đã nộp là số dòng `DA_NOP` và số chưa xác nhận là phần còn lại. |
| Tiện ích `totalAmount`, `paidAmount`, `unpaidAmount`, `byType` | Cộng `items[].amount` toàn bộ hoặc theo trạng thái `DA_NOP`/`CHUA_NOP`. Dữ liệu được nhóm lại theo loại trong `byType`. Bỏ lọc loại trả cả ba nhóm, kể cả nhóm rỗng. Lọc loại trả một nhóm. Cộng các nhóm để đối chiếu với tổng tương ứng. |
| Tổng hợp căn `apartmentId`, `apartmentCode`, `floor`, `areaM2`, `status`, `ownerName`, `ownerPhone` | Từ hồ sơ `apartments` của căn yêu cầu tại lúc đọc. |
| Tổng hợp căn `activeMotorbikeCount`, `activeCarCount` | Đếm xe `ACTIVE` của căn, theo `XE_MAY` và `O_TO`. Đối chiếu danh sách xe lọc cùng căn và trạng thái. |
| Tổng hợp căn `totalFeeDebt`, `unpaidFees` | Các dòng chưa tất toán thuộc `BAT_BUOC` và `GUI_XE` của căn, qua mọi kỳ. Cộng `unpaidFees[].amountRemaining` để đối chiếu `totalFeeDebt`. |
| Tổng hợp căn `totalUtilityDebt`, `unpaidUtilities` | Các hóa đơn `CHUA_NOP` của căn, qua mọi kỳ. Cộng `unpaidUtilities[].amount` để đối chiếu `totalUtilityDebt`. |
| Tổng hợp căn `totalVoluntaryContributed`, `voluntaryContributions` | Dòng đóng góp `TU_NGUYEN` của căn, qua mọi kỳ. Cộng `voluntaryContributions[].amountPaid` để đối chiếu tổng đóng góp. |

Ví dụ trong cùng căn còn 150.000 phí bắt buộc, 10.000 phí gửi xe và 120.000 hóa đơn nước chưa nộp, còn hóa đơn điện 900.000 đã trả và căn đã đóng góp 250.000. Tổng hợp căn trả `totalFeeDebt = 160000`, `totalUtilityDebt = 120000` và `totalVoluntaryContributed = 250000`. Báo cáo tiện ích của kỳ vẫn có 900.000 ở `paidAmount`.

## Kiểm thử tích hợp

`StatisticFlowTests` dùng JWT và HTTP loopback trên [MySQL fixture biệt lập](flow2-residency.md#chạy-kiểm-thử). Đồng hồ thống kê được cố định ở ngày 15/07/2027 để kiểm tra biên ngày tạm vắng, quay về và sự kiện tương lai. Các khoản thu, đóng góp và hóa đơn được tạo qua API, sau đó đối chiếu tổng và chi tiết của sáu báo cáo.

~~~powershell
.\mvnw.cmd --batch-mode --no-transfer-progress clean '-Dtest=StatisticFlowTests,StatisticServiceTests,ResidencyFeePaymentHttpTests,ResidencyEventTests' test
~~~
