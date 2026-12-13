import axiosClient, { USE_MOCK } from './axiosClient';
import { mockApartments, mockDelay, mockError } from './mockData';

/*
 * API Luồng 2 — căn hộ và cư trú (docs/integration/flow2-residency.md). Chỉ MANAGER ghi được; ADMIN nhận 403.
 * ACCOUNTANT chỉ đọc bản rút gọn: căn { id, apartmentCode, areaM2 }, cư dân { id, apartmentId, fullName },
 * biến động { id, residentId, changeType, startDate, endDate, apartmentId, destinationApartmentId };
 * không xem được GET /residents/{id} và /residents/{id}/details.
 *   GET   /apartments?apartmentCode=&page=&size=      -> Page<ApartmentResponse>
 *   POST  /apartments                                  -> ApartmentResponse (409 mã trùng)
 *   GET   /apartments/{id} · PATCH /apartments/{id}    -> ApartmentResponse ("" xoá chủ căn / SĐT)
 *   GET   /apartments/{id}/residency-events            -> Page<ResidencyEventResponse>
 *   POST  /residents  (header Idempotency-Key: UUID)   -> ResidentResponse { id, apartmentId, fullName, dateOfBirth }
 *   GET   /residents?apartmentId=&page=&size=          -> Page<ResidentResponse>
 *   GET   /residents/{id}/details                      -> ResidentDetailsResponse (có CCCD, trạng thái, ngày đến/đi)
 *   PATCH /residents/{id}/details                      -> ResidentResponse ("" xoá cccd / gender / phone / relationshipToOwner)
 *   POST  /residents/{id}/residency-events             -> ResidencyEventResponse
 *   GET   /residents/{id}/residency-events             -> Page<ResidencyEventResponse>
 * Trang: { items, page, size, totalElements }, page bắt đầu từ 0, size 1–100.
 */

const MAX_PAGE_SIZE = 100;

// ---------- Mock: giữ dữ liệu trong bộ nhớ, mất khi tải lại trang ----------

const store = {
    apartments: structuredClone(mockApartments),
    residents: [
        { id: 1, apartmentId: 2, fullName: 'Nguyễn Minh Quân', dateOfBirth: '1980-03-12', cccd: '001080000001', gender: 'NAM', phone: '0912000102', relationshipToOwner: 'Chủ hộ', residencyStatus: 'THUONG_TRU', moveInDate: '2024-01-15', moveOutDate: null },
        { id: 2, apartmentId: 2, fullName: 'Phạm Thu Hà', dateOfBirth: '1984-07-01', cccd: null, gender: 'NU', phone: null, relationshipToOwner: 'Vợ', residencyStatus: 'THUONG_TRU', moveInDate: '2024-01-15', moveOutDate: null },
        { id: 3, apartmentId: 3, fullName: 'Trần Văn Nam', dateOfBirth: '1975-11-20', cccd: '001075000003', gender: 'NAM', phone: '0912000103', relationshipToOwner: 'Chủ hộ', residencyStatus: 'TAM_TRU', moveInDate: '2025-06-01', moveOutDate: null },
    ],
    events: [],
};
const nextId = (list) => Math.max(0, ...list.map((i) => i.id)) + 1;
const toPage = (list, { page = 0, size = 20 } = {}) =>
    mockDelay({ items: list.slice(page * size, (page + 1) * size), page, size, totalElements: list.length });
const basic = ({ id, apartmentId, fullName, dateOfBirth }) => ({ id, apartmentId, fullName, dateOfBirth });
const ACTIVE = ['THUONG_TRU', 'TAM_TRU'];

function mockSaveApartment(id, data) {
    const code = data.apartmentCode?.trim();
    if (code && store.apartments.some((a) => a.id !== id && a.apartmentCode.toLowerCase() === code.toLowerCase())) {
        return mockError(409, 'Mã căn hộ đã tồn tại');
    }
    const current = store.apartments.find((a) => a.id === id);
    const patch = Object.fromEntries(Object.entries(data).map(([k, v]) => [k, v === '' ? null : v]));
    const apartment = id
        ? { ...current, ...patch }
        : { apartmentType: 'RESIDENTIAL', status: 'OCCUPIED', ownerName: null, ownerPhone: null, ...patch, id: nextId(store.apartments) };
    store.apartments = id ? store.apartments.map((a) => (a.id === id ? apartment : a)) : [...store.apartments, apartment];
    return mockDelay(apartment);
}

function mockAddEvent(resident, changeType, data, apartmentId, destinationApartmentId = null) {
    const event = {
        id: nextId(store.events), residentId: resident.id, changeType, startDate: data.startDate, endDate: null,
        reason: data.reason ?? null, createdAt: new Date().toISOString().slice(0, 19), apartmentId, destinationApartmentId,
        recordedBy: 1, ...(data.expectedReturnDate ? { expectedReturnDate: data.expectedReturnDate } : {}),
    };
    store.events.push(event);
    return event;
}

function mockCreateResident(data) {
    if (data.cccd && store.residents.some((r) => r.cccd === data.cccd)) return mockError(409, 'Số CCCD đã tồn tại');
    const { startDate, reason, residencyStatus = 'THUONG_TRU', ...rest } = data;
    const resident = { cccd: null, gender: null, phone: null, relationshipToOwner: null, dateOfBirth: null, ...rest, id: nextId(store.residents), residencyStatus, moveInDate: startDate, moveOutDate: null };
    store.residents.push(resident);
    mockAddEvent(resident, residencyStatus === 'TAM_TRU' ? 'TAM_TRU' : 'CHUYEN_DEN', { startDate, reason }, resident.apartmentId);
    return mockDelay(basic(resident));
}

function mockRecordEvent(id, data) {
    const resident = store.residents.find((r) => r.id === id);
    const { changeType, apartmentId } = data;
    if (resident.residencyStatus === 'DA_KHAI_TU') return mockError(409, 'Cư dân đã được khai tử.');
    const isOut = resident.residencyStatus === 'DA_CHUYEN_DI';
    if (['CHUYEN_DEN', 'TAM_TRU'].includes(changeType)) {
        if (!isOut) return mockError(409, 'Chỉ tiếp nhận lại cư dân đã chuyển đi.');
        Object.assign(resident, { apartmentId, residencyStatus: changeType === 'TAM_TRU' ? 'TAM_TRU' : 'THUONG_TRU', moveInDate: data.startDate, moveOutDate: null });
        return mockDelay(mockAddEvent(resident, changeType, data, apartmentId));
    }
    if (isOut) return mockError(409, 'Cư dân đã chuyển đi.');
    if (changeType === 'CHUYEN_CAN') {
        if (apartmentId === resident.apartmentId) return mockError(400, 'Căn đích phải khác căn nguồn.');
        const event = mockAddEvent(resident, changeType, data, resident.apartmentId, apartmentId);
        resident.apartmentId = apartmentId;
        return mockDelay(event);
    }
    if (['CHUYEN_DI', 'KHAI_TU'].includes(changeType)) {
        Object.assign(resident, { residencyStatus: changeType === 'KHAI_TU' ? 'DA_KHAI_TU' : 'DA_CHUYEN_DI', moveOutDate: data.startDate });
    }
    return mockDelay(mockAddEvent(resident, changeType, data, resident.apartmentId));
}

const byNewest = (a, b) => b.createdAt.localeCompare(a.createdAt) || b.id - a.id;

// ---------- Căn hộ ----------

export function getApartments(params = {}) {
    if (!USE_MOCK) return axiosClient.get('/apartments', { params });
    const code = params.apartmentCode?.trim().toLowerCase();
    return toPage(store.apartments.filter((a) => !code || a.apartmentCode.toLowerCase() === code), params);
}

/** Lấy toàn bộ căn hộ (gộp các trang tối đa 100 phần tử) cho ô chọn căn. */
export async function getAllApartments() {
    const all = [];
    for (let page = 0; ; page += 1) {
        const result = await getApartments({ page, size: MAX_PAGE_SIZE });
        all.push(...result.items);
        if (all.length >= result.totalElements || result.items.length === 0) return all;
    }
}

/**
 * Danh sách căn cho ô chọn căn ở các trang dùng chung nhiều vai trò. ADMIN không xem được /apartments (403),
 * khi đó lấy từ fallback(): Promise<{ id, apartmentCode }[]>, VD gom từ các dòng xe / hoá đơn đã có.
 */
export async function getApartmentsOrFallback(fallback) {
    let list;
    try {
        list = await getAllApartments();
    } catch (error) {
        if (error?.response?.status !== 403) throw error;
        const items = await fallback();
        list = [...new Map(items.map((a) => [a.id, a])).values()];
    }
    return [...list].sort((a, b) => a.apartmentCode.localeCompare(b.apartmentCode));
}

export function createApartment(data) {
    return USE_MOCK ? mockSaveApartment(null, data) : axiosClient.post('/apartments', data);
}

export function updateApartment(id, data) {
    return USE_MOCK ? mockSaveApartment(id, data) : axiosClient.patch(`/apartments/${id}`, data);
}

export function getApartmentEvents(id, params = {}) {
    if (!USE_MOCK) return axiosClient.get(`/apartments/${id}/residency-events`, { params });
    return toPage(store.events.filter((e) => e.apartmentId === id || e.destinationApartmentId === id).sort(byNewest), params);
}

// ---------- Cư dân ----------

export function getResidents(apartmentId, params = {}) {
    if (!USE_MOCK) return axiosClient.get('/residents', { params: { apartmentId, ...params } });
    const list = store.residents.filter((r) => r.apartmentId === apartmentId && ACTIVE.includes(r.residencyStatus));
    return toPage(list.map(basic), params);
}

export function getResidentDetails(id) {
    if (!USE_MOCK) return axiosClient.get(`/residents/${id}/details`);
    return mockDelay(store.residents.find((r) => r.id === id));
}

/**
 * Tiếp nhận cư dân mới. idempotencyKey: UUID, giữ nguyên khi gửi lại cùng một yêu cầu
 * (VD bấm lưu lại sau lỗi mạng) để backend không tạo trùng hồ sơ.
 */

export function createResident(data, idempotencyKey) {
    if (USE_MOCK) return mockCreateResident(data);
    return axiosClient.post('/residents', data, { headers: { 'Idempotency-Key': idempotencyKey } });
}

export function updateResidentDetails(id, data) {
    if (!USE_MOCK) return axiosClient.patch(`/residents/${id}/details`, data);
    const resident = store.residents.find((r) => r.id === id);
    if (data.cccd && store.residents.some((r) => r.id !== id && r.cccd === data.cccd)) return mockError(409, 'Số CCCD đã tồn tại');
    Object.entries(data).forEach(([k, v]) => {
        resident[k] = v === '' ? null : v;
    });
    return mockDelay(basic(resident));
}

export function recordResidencyEvent(residentId, data) {
    return USE_MOCK ? mockRecordEvent(residentId, data) : axiosClient.post(`/residents/${residentId}/residency-events`, data);
}

export function getResidentEvents(residentId, params = {}) {
    if (!USE_MOCK) return axiosClient.get(`/residents/${residentId}/residency-events`, { params });
    return toPage(store.events.filter((e) => e.residentId === residentId).sort(byNewest), params);
}
