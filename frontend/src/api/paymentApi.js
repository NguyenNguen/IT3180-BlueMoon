import axiosClient, { USE_MOCK } from './axiosClient';
import { feeMockStore as store } from './feeApi';
import { mockApartments, mockDelay, mockError, mockUsers } from './mockData';
import { getCurrentUser } from '../utils/auth';

/*
 * API Luồng 4 — thu phí và đóng góp (docs/integration/flow4-payments-statistics.md).
 * ADMIN, MANAGER, ACCOUNTANT. Mỗi dòng là tổng hợp theo cặp căn hộ–đợt thu.
 *   GET  /payments?campaignId=&apartmentId=&status=   -> PaymentResponse[]
 *   GET  /payments/{id}                               -> PaymentResponse
 *   POST /payments/pay { apartmentId, campaignId, amountPaid, payerName, note? } -> PaymentResponse
 *        Bắt buộc: cộng dồn vào dòng công nợ, không vượt số còn thiếu (400). Tự nguyện: tạo dòng nếu chưa có.
 */

const cleanParams = (params = {}) =>
    Object.fromEntries(Object.entries(params).filter(([, v]) => v !== null && v !== undefined && v !== ''));

// ---------- Mock: dùng chung dữ liệu với feeApi ----------

function mockRecordPayment({ apartmentId, campaignId, amountPaid, payerName, note }) {
    const campaign = store.campaigns.find((c) => c.id === campaignId);
    const apartment = mockApartments.find((a) => a.id === apartmentId);
    if (!campaign || !apartment) return mockError(404, 'Không tìm thấy căn hộ hoặc đợt thu');
    const isVoluntary = campaign.feeCategory === 'TU_NGUYEN';
    let payment = store.payments.find((p) => p.campaignId === campaignId && p.apartmentId === apartmentId);
    if (!payment) {
        if (!isVoluntary) return mockError(404, 'Căn hộ chưa có công nợ trong đợt thu này');
        payment = { id: Math.max(0, ...store.payments.map((p) => p.id)) + 1, apartmentId, apartmentCode: apartment.apartmentCode, campaignId, campaignTitle: campaign.title, amountDue: 0, amountPaid: 0, note: null };
        store.payments.push(payment);
    }
    const paid = Number(payment.amountPaid) + Number(amountPaid);
    if (!isVoluntary) {
        if (payment.status === 'DA_NOP') return mockError(400, 'Căn hộ này đã hoàn thành nghĩa vụ nộp phí cho đợt thu này.');
        if (paid > Number(payment.amountDue)) return mockError(400, 'Số tiền nộp vượt quá số còn thiếu.');
    }
    const user = mockUsers.find((u) => u.username === getCurrentUser()?.username) ?? mockUsers[0];
    Object.assign(payment, {
        amountPaid: paid,
        status: isVoluntary || paid >= Number(payment.amountDue) ? 'DA_NOP' : 'NOP_MOT_PHAN',
        paymentDate: new Date().toISOString().slice(0, 19),
        payerName,
        collectedById: user.id,
        collectedByName: user.fullName,
        note: [payment.note, note].filter(Boolean).join(' | ') || null,
    });
    return mockDelay(payment);
}

// ---------- API ----------

export function getPayments(params) {
    if (!USE_MOCK) return axiosClient.get('/payments', { params: cleanParams(params) });
    const { campaignId, apartmentId, status } = params ?? {};
    return mockDelay(
        store.payments.filter(
            (p) =>
                (!campaignId || p.campaignId === campaignId) &&
                (!apartmentId || p.apartmentId === apartmentId) &&
                (!status || p.status === status)
        )
    );
}

export function getPayment(id) {
    return USE_MOCK ? mockDelay(store.payments.find((p) => p.id === id)) : axiosClient.get(`/payments/${id}`);
}

export function recordPayment(data) {
    return USE_MOCK ? mockRecordPayment(data) : axiosClient.post('/payments/pay', data);
}
