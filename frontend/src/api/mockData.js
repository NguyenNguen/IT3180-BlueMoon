/**
 * Dữ liệu giả lấy theo database/seed_data.sql, dùng khi USE_MOCK = true.
 * Tên trường theo camelCase giống JSON mà Spring Boot trả về.
 * Khi backend chạy được thì không cần sửa file này, chỉ cần tắt USE_MOCK.
 */

export const mockUsers = [
    { id: 1, username: 'admin', fullName: 'Nguyễn Văn An', email: 'admin@bluemoon.vn', phone: '0901000001', role: 'ADMIN', isActive: true },
    { id: 2, username: 'manager1', fullName: 'Trần Thị Bình', email: 'manager@bluemoon.vn', phone: '0901000002', role: 'MANAGER', isActive: true },
    { id: 3, username: 'ketoan1', fullName: 'Lê Hoàng Cường', email: 'ketoan@bluemoon.vn', phone: '0901000003', role: 'ACCOUNTANT', isActive: true },
    { id: 4, username: 'pending_user', fullName: 'Phạm Minh Duy', email: 'pending@bluemoon.vn', phone: '0901000004', role: 'ACCOUNTANT', isActive: false },
];

export const mockApartments = [
    { id: 1, apartmentCode: 'K01', floor: 1, areaM2: 45.0, apartmentType: 'KIOT', status: 'OCCUPIED', ownerName: 'Hoàng Văn Đức', ownerPhone: '0912000101' },
    { id: 2, apartmentCode: 'P601', floor: 6, areaM2: 75.5, apartmentType: 'RESIDENTIAL', status: 'OCCUPIED', ownerName: 'Nguyễn Minh Quân', ownerPhone: '0912000102' },
    { id: 3, apartmentCode: 'P1002', floor: 10, areaM2: 90.0, apartmentType: 'RESIDENTIAL', status: 'OCCUPIED', ownerName: 'Trần Văn Nam', ownerPhone: '0912000103' },
    { id: 4, apartmentCode: 'P1505', floor: 15, areaM2: 82.0, apartmentType: 'RESIDENTIAL', status: 'OCCUPIED', ownerName: 'Lê Thị Hương', ownerPhone: '0912000104' },
    { id: 5, apartmentCode: 'P2008', floor: 20, areaM2: 68.0, apartmentType: 'RESIDENTIAL', status: 'VACANT', ownerName: null, ownerPhone: null },
    { id: 6, apartmentCode: 'PH3001', floor: 30, areaM2: 160.0, apartmentType: 'PENTHOUSE', status: 'OCCUPIED', ownerName: 'Đỗ Quốc Khánh', ownerPhone: '0912000106' },
];

export const mockFeeTypes = [
    { id: 1, name: 'Phí dịch vụ chung cư', category: 'BAT_BUOC', parkingVehicleType: null, unitPrice: 6000, unit: 'VND/m2/thang', description: 'Vệ sinh, thu gom rác, bảo dưỡng cảnh quan và an ninh chung cư', isActive: true },
    { id: 2, name: 'Phí quản lý chung cư', category: 'BAT_BUOC', parkingVehicleType: null, unitPrice: 7000, unit: 'VND/m2/thang', description: 'Chi phí vận hành và quản lý tòa nhà BlueMoon', isActive: true },
    { id: 3, name: 'Quỹ vì người nghèo', category: 'TU_NGUYEN', parkingVehicleType: null, unitPrice: 0, unit: 'Tự nguyện', description: 'Đóng góp tự nguyện phối hợp UBND phường hỗ trợ hộ khó khăn', isActive: true },
    { id: 4, name: 'Quỹ vì biển đảo Việt Nam', category: 'TU_NGUYEN', parkingVehicleType: null, unitPrice: 0, unit: 'Tự nguyện', description: 'Đóng góp tự nguyện hướng về biển đảo quê hương', isActive: true },
    { id: 5, name: 'Phí gửi xe máy', category: 'GUI_XE', parkingVehicleType: 'XE_MAY', unitPrice: 70000, unit: 'VND/xe/thang', description: 'Phí trông giữ xe máy hàng tháng tại tầng hầm (v2.0)', isActive: true },
    { id: 6, name: 'Phí gửi ô tô', category: 'GUI_XE', parkingVehicleType: 'O_TO', unitPrice: 1200000, unit: 'VND/xe/thang', description: 'Phí trông giữ ô tô hàng tháng tại tầng hầm (v2.0)', isActive: true },
];

const campaign = (id, feeTypeId, title, unitPrice, billingMonth, billingYear, startDate, dueDate, createdById) => {
    const feeType = mockFeeTypes.find((f) => f.id === feeTypeId);
    const creator = mockUsers.find((u) => u.id === createdById);
    return {
        id, feeTypeId, feeTypeName: feeType.name, feeCategory: feeType.category, parkingVehicleType: feeType.parkingVehicleType,
        title, unitPrice, billingMonth, billingYear, startDate, dueDate,
        createdById, createdByName: creator.fullName, createdAt: `${startDate}T08:00:00`,
    };
};

export const mockFeeCampaigns = [
    campaign(1, 1, 'Phí dịch vụ Tháng 12/2026', 6000, 12, 2026, '2026-12-01', '2026-12-15', 1),
    campaign(2, 2, 'Phí quản lý Tháng 12/2026', 7000, 12, 2026, '2026-12-01', '2026-12-15', 1),
    campaign(3, 3, 'Đợt quyên góp Quỹ vì người nghèo Năm 2026', 0, null, 2026, '2026-11-15', '2026-12-31', 2),
    campaign(4, 4, 'Đợt quyên góp Quỹ vì biển đảo VN Năm 2026', 0, null, 2026, '2026-11-20', '2026-12-31', 2),
    campaign(5, 5, 'Phí gửi xe máy Tháng 12/2026', 70000, 12, 2026, '2026-12-01', '2026-12-15', 3),
    campaign(6, 6, 'Phí gửi ô tô Tháng 12/2026', 1200000, 12, 2026, '2026-12-01', '2026-12-15', 3),
];

/** Công nợ giả (PaymentResponse), chỉ đủ để xem chi tiết đợt thu khi chạy mock. */
export const mockPayments = [
    { id: 1, apartmentId: 2, apartmentCode: 'P601', campaignId: 1, campaignTitle: 'Phí dịch vụ Tháng 12/2026', amountDue: 453000, amountPaid: 453000, status: 'DA_NOP', paymentDate: '2026-12-05T09:30:00', payerName: 'Nguyễn Minh Quân', note: null },
    { id: 2, apartmentId: 3, apartmentCode: 'P1002', campaignId: 1, campaignTitle: 'Phí dịch vụ Tháng 12/2026', amountDue: 540000, amountPaid: 200000, status: 'NOP_MOT_PHAN', paymentDate: '2026-12-06T10:00:00', payerName: 'Trần Văn Nam', note: null },
    { id: 3, apartmentId: 4, apartmentCode: 'P1505', campaignId: 1, campaignTitle: 'Phí dịch vụ Tháng 12/2026', amountDue: 492000, amountPaid: 0, status: 'CHUA_NOP', paymentDate: null, payerName: null, note: null },
];

/** Giả lập độ trễ mạng để thấy được trạng thái loading. */
export function mockDelay(data, ms = 300) {
    return new Promise((resolve) => setTimeout(() => resolve(structuredClone(data)), ms));
}

/**
 * Tạo lỗi có cùng hình dạng với lỗi axios + ErrorResponse của backend,
 * để code xử lý lỗi ở pages/ chạy giống hệt khi dùng API thật.
 */
export function mockError(status, message, fieldErrors = null, ms = 300) {
    return new Promise((_, reject) =>
        setTimeout(
            () =>
                reject({
                    response: {
                        status,
                        data: { timestamp: new Date().toISOString(), status, message, fieldErrors },
                    },
                }),
            ms
        )
    );
}
