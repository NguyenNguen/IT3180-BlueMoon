/**
 * Nhãn tiếng Việt và màu Tag (Ant Design) cho các giá trị ENUM trong database/schema.sql.
 * Khi thêm giá trị ENUM mới trong schema thì bổ sung ở đây.
 */

export const ROLE = {
    ADMIN: { label: 'Quản trị viên', color: 'red' },
    MANAGER: { label: 'Quản lý', color: 'blue' },
    ACCOUNTANT: { label: 'Kế toán', color: 'green' },
};

export const APARTMENT_TYPE = {
    KIOT: { label: 'Kiot', color: 'orange' },
    RESIDENTIAL: { label: 'Căn hộ ở', color: 'blue' },
    PENTHOUSE: { label: 'Penthouse', color: 'purple' },
};

export const APARTMENT_STATUS = {
    OCCUPIED: { label: 'Đang ở', color: 'green' },
    VACANT: { label: 'Còn trống', color: 'default' },
};

export const GENDER = {
    NAM: { label: 'Nam' },
    NU: { label: 'Nữ' },
    KHAC: { label: 'Khác' },
};

export const RESIDENCY_STATUS = {
    THUONG_TRU: { label: 'Thường trú', color: 'green' },
    TAM_TRU: { label: 'Tạm trú', color: 'blue' },
    TAM_VANG: { label: 'Tạm vắng', color: 'orange' },
    DA_CHUYEN_DI: { label: 'Đã chuyển đi', color: 'default' },
    DA_KHAI_TU: { label: 'Đã khai tử', color: 'default' },
};

export const RESIDENCY_CHANGE_TYPE = {
    CHUYEN_DEN: { label: 'Chuyển đến', color: 'green' },
    TAM_TRU: { label: 'Tạm trú', color: 'blue' },
    TAM_VANG: { label: 'Tạm vắng', color: 'orange' },
    QUAY_VE: { label: 'Quay về', color: 'cyan' }, // thêm bởi database/migrations/001_residency_absences.sql
    CHUYEN_CAN: { label: 'Chuyển căn', color: 'purple' },
    CHUYEN_DI: { label: 'Chuyển đi', color: 'default' },
    KHAI_TU: { label: 'Khai tử', color: 'default' },
};

export const FEE_CATEGORY = {
    BAT_BUOC: { label: 'Bắt buộc', color: 'red' },
    TU_NGUYEN: { label: 'Tự nguyện', color: 'green' },
    GUI_XE: { label: 'Gửi xe', color: 'blue' },
    TIEN_ICH: { label: 'Tiện ích', color: 'purple' },
};

export const PAYMENT_STATUS = {
    CHUA_NOP: { label: 'Chưa nộp', color: 'red' },
    NOP_MOT_PHAN: { label: 'Nộp một phần', color: 'orange' },
    DA_NOP: { label: 'Đã nộp', color: 'green' },
};

export const VEHICLE_TYPE = {
    XE_MAY: { label: 'Xe máy' },
    O_TO: { label: 'Ô tô' },
};

export const VEHICLE_STATUS = {
    ACTIVE: { label: 'Đang gửi', color: 'green' },
    INACTIVE: { label: 'Đã huỷ', color: 'default' },
};

export const UTILITY_TYPE = {
    DIEN: { label: 'Điện', color: 'gold' },
    NUOC: { label: 'Nước', color: 'cyan' },
    INTERNET: { label: 'Internet', color: 'geekblue' },
};

export const UTILITY_STATUS = {
    CHUA_NOP: { label: 'Chưa nộp', color: 'red' },
    DA_NOP: { label: 'Đã nộp', color: 'green' },
};

/** Chuyển một bảng enum thành options cho <Select>. */
export function toOptions(enumMap) {
    return Object.entries(enumMap).map(([value, { label }]) => ({ value, label }));
}
