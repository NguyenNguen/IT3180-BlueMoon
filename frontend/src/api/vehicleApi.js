import axiosClient, { USE_MOCK } from './axiosClient';
import { mockApartments, mockDelay, mockError } from './mockData';

/*
 * API Luồng 5 — phương tiện (docs/integration/flow5-vehicles-utilities.md).
 *   GET   /vehicles?apartmentId=&apartmentCode=&vehicleType=&status=&licensePlate=  -> VehicleResponse[]
 *         (apartmentCode khớp toàn mã, licensePlate khớp một phần)
 *   POST  /vehicles                       -> 201 VehicleResponse (400 căn trống, 409 trùng biển số)
 *   PUT   /vehicles/{id}                  -> VehicleResponse (bỏ status / registeredDate để giữ nguyên;
 *                                            ACCOUNTANT chuyển ACTIVE -> INACTIVE nhận 403)
 *   PATCH /vehicles/{id}/deactivate       (ADMIN, MANAGER) -> VehicleResponse status INACTIVE
 *   DELETE /vehicles/{id}                 (ADMIN, MANAGER) cũng chỉ đặt INACTIVE, nên frontend dùng PATCH deactivate.
 */

const cleanParams = (params = {}) =>
    Object.fromEntries(Object.entries(params).filter(([, v]) => v !== null && v !== undefined && v !== ''));

// ---------- Mock ----------

const today = () => new Date().toISOString().slice(0, 10);
const store = {
    vehicles: [
        { id: 1, apartmentId: 2, licensePlate: '29B1-123.45', vehicleType: 'XE_MAY', ownerName: 'Nguyễn Minh Quân', registeredDate: '2025-02-10', status: 'ACTIVE' },
        { id: 2, apartmentId: 2, licensePlate: '30A-456.78', vehicleType: 'O_TO', ownerName: 'Nguyễn Minh Quân', registeredDate: '2025-02-10', status: 'ACTIVE' },
        { id: 3, apartmentId: 3, licensePlate: '29C1-888.99', vehicleType: 'XE_MAY', ownerName: 'Trần Văn Nam', registeredDate: '2025-06-15', status: 'INACTIVE' },
    ],
};
const withCode = (v) => ({ ...v, apartmentCode: mockApartments.find((a) => a.id === v.apartmentId)?.apartmentCode });

function mockSave(id, data) {
    const plate = data.licensePlate.trim().toUpperCase();
    if (store.vehicles.some((v) => v.id !== id && v.licensePlate === plate)) return mockError(409, 'Biển số xe đã được đăng ký');
    const apartment = mockApartments.find((a) => a.id === data.apartmentId);
    if (!apartment) return mockError(404, 'Không tìm thấy căn hộ');
    const current = store.vehicles.find((v) => v.id === id);
    const status = data.status ?? current?.status ?? 'ACTIVE';
    if (status === 'ACTIVE' && apartment.status === 'VACANT') return mockError(400, 'Căn hộ đang trống, không thể đăng ký gửi xe.');
    const vehicle = {
        ...current,
        ...data,
        licensePlate: plate,
        status,
        registeredDate: data.registeredDate ?? current?.registeredDate ?? today(),
        id: id ?? Math.max(0, ...store.vehicles.map((v) => v.id)) + 1,
    };
    store.vehicles = id ? store.vehicles.map((v) => (v.id === id ? vehicle : v)) : [...store.vehicles, vehicle];
    return mockDelay(withCode(vehicle));
}

// ---------- API ----------

export function getVehicles(params) {
    if (!USE_MOCK) return axiosClient.get('/vehicles', { params: cleanParams(params) });
    const { apartmentId, apartmentCode, vehicleType, status, licensePlate } = params ?? {};
    const plate = licensePlate?.trim().toUpperCase();
    return mockDelay(
        store.vehicles
            .map(withCode)
            .filter(
                (v) =>
                    (!apartmentId || v.apartmentId === apartmentId) &&
                    (!apartmentCode || v.apartmentCode?.toLowerCase() === apartmentCode.trim().toLowerCase()) &&
                    (!vehicleType || v.vehicleType === vehicleType) &&
                    (!status || v.status === status) &&
                    (!plate || v.licensePlate.includes(plate))
            )
    );
}

export function createVehicle(data) {
    return USE_MOCK ? mockSave(null, data) : axiosClient.post('/vehicles', data);
}

export function updateVehicle(id, data) {
    return USE_MOCK ? mockSave(id, data) : axiosClient.put(`/vehicles/${id}`, data);
}

export function deactivateVehicle(id) {
    if (!USE_MOCK) return axiosClient.patch(`/vehicles/${id}/deactivate`);
    const vehicle = store.vehicles.find((v) => v.id === id);
    if (vehicle.status === 'INACTIVE') return mockError(400, 'Xe đã ngừng gửi');
    vehicle.status = 'INACTIVE';
    return mockDelay(withCode(vehicle));
}
