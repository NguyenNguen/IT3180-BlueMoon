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
