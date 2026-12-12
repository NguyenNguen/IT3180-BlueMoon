import axiosClient, { USE_MOCK } from './axiosClient';
import { mockApartments, mockDelay, mockError } from './mockData';

/*
 * API Luồng 5 — thu hộ điện, nước, internet (docs/integration/flow5-vehicles-utilities.md).
 *   GET    /utility-bills?apartmentId=&apartmentCode=&utilityType=&month=&year=&status= -> UtilityBillResponse[]
 *   POST   /utility-bills          -> 201 (409 trùng căn–loại–tháng–năm)
 *   POST   /utility-bills/batch    [UtilityBillRequest, ...] -> 201 mảng; chỉ ghi khi cả lô hợp lệ
 *   PUT    /utility-bills/{id}     -> 200 (400 nếu đã nộp)
 *   PUT    /utility-bills/{id}/pay -> 200 status DA_NOP, paymentDate do backend ghi
 *   DELETE /utility-bills/{id}     (ADMIN, MANAGER) -> 204 (400 nếu đã nộp)
 */

const cleanParams = (params = {}) =>
    Object.fromEntries(Object.entries(params).filter(([, v]) => v !== null && v !== undefined && v !== ''));

// ---------- Mock ----------

const store = {
    bills: [
        { id: 1, apartmentId: 2, utilityType: 'DIEN', billingMonth: 11, billingYear: 2026, amount: 850000, status: 'DA_NOP', paymentDate: '2026-11-28T09:15:00' },
        { id: 2, apartmentId: 2, utilityType: 'NUOC', billingMonth: 11, billingYear: 2026, amount: 180000, status: 'CHUA_NOP', paymentDate: null },
        { id: 3, apartmentId: 3, utilityType: 'INTERNET', billingMonth: 11, billingYear: 2026, amount: 220000, status: 'CHUA_NOP', paymentDate: null },
    ],
};
const withApartment = (b) => {
    const apartment = mockApartments.find((a) => a.id === b.apartmentId);
    return { ...b, apartmentCode: apartment?.apartmentCode, ownerName: apartment?.ownerName };
};
const samePeriod = (a, b) =>
    a.apartmentId === b.apartmentId && a.utilityType === b.utilityType && a.billingMonth === b.billingMonth && a.billingYear === b.billingYear;
const nextId = () => Math.max(0, ...store.bills.map((b) => b.id)) + 1;

function mockSave(id, data) {
    const current = store.bills.find((b) => b.id === id);
    if (current?.status === 'DA_NOP') return mockError(400, 'Hoá đơn đã thanh toán, không thể sửa.');
    if (store.bills.some((b) => b.id !== id && samePeriod(b, data))) return mockError(409, 'Căn hộ đã có hoá đơn loại này trong kỳ.');
    const bill = { status: 'CHUA_NOP', paymentDate: null, ...current, ...data, id: id ?? nextId() };
    store.bills = id ? store.bills.map((b) => (b.id === id ? bill : b)) : [...store.bills, bill];
    return mockDelay(withApartment(bill));
}

function mockBatch(list) {
    const conflict = list.find((row, i) => store.bills.some((b) => samePeriod(b, row)) || list.some((o, j) => j < i && samePeriod(o, row)));
    if (conflict) return mockError(409, 'Có hoá đơn trùng căn–loại–kỳ trong lô hoặc đã tồn tại.');
    const created = list.map((row) => ({ status: 'CHUA_NOP', paymentDate: null, ...row, id: nextId() + list.indexOf(row) }));
    store.bills.push(...created);
    return mockDelay(created.map(withApartment));
}

// ---------- API ----------

export function getUtilityBills(params) {
    if (!USE_MOCK) return axiosClient.get('/utility-bills', { params: cleanParams(params) });
    const { apartmentId, utilityType, month, year, status } = params ?? {};
    return mockDelay(
        store.bills
            .filter(
                (b) =>
                    (!apartmentId || b.apartmentId === apartmentId) &&
                    (!utilityType || b.utilityType === utilityType) &&
                    (!month || b.billingMonth === month) &&
                    (!year || b.billingYear === year) &&
                    (!status || b.status === status)
            )
            .map(withApartment)
    );
}

export function createUtilityBill(data) {
    return USE_MOCK ? mockSave(null, data) : axiosClient.post('/utility-bills', data);
}

export function createUtilityBillsBatch(list) {
    return USE_MOCK ? mockBatch(list) : axiosClient.post('/utility-bills/batch', list);
}

export function updateUtilityBill(id, data) {
    return USE_MOCK ? mockSave(id, data) : axiosClient.put(`/utility-bills/${id}`, data);
}

export function payUtilityBill(id) {
    if (!USE_MOCK) return axiosClient.put(`/utility-bills/${id}/pay`);
    const bill = store.bills.find((b) => b.id === id);
    if (bill.status === 'DA_NOP') return mockError(400, 'Hoá đơn đã được thanh toán.');
    Object.assign(bill, { status: 'DA_NOP', paymentDate: new Date().toISOString().slice(0, 19) });
    return mockDelay(withApartment(bill));
}

export function deleteUtilityBill(id) {
    if (!USE_MOCK) return axiosClient.delete(`/utility-bills/${id}`);
    if (store.bills.find((b) => b.id === id)?.status === 'DA_NOP') return mockError(400, 'Hoá đơn đã thanh toán, không thể xoá.');
    store.bills = store.bills.filter((b) => b.id !== id);
    return mockDelay(null);
}
