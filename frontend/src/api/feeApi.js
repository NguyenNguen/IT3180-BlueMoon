import axiosClient, { USE_MOCK } from './axiosClient';
import { mockApartments, mockDelay, mockError, mockFeeCampaigns, mockFeeTypes, mockPayments, mockUsers } from './mockData';
import { getCurrentUser } from '../utils/auth';

/*
 * API Luồng 3 — loại phí và đợt thu (docs/integration/flow3-fee-types-campaigns.md).
 * Loại phí: cả 3 vai trò xem, chỉ ADMIN ghi. Đợt thu: chỉ ACCOUNTANT.
 *   GET    /fee-types?category=&activeOnly=        -> FeeTypeResponse[]
 *   POST   /fee-types                              (ADMIN) -> FeeTypeResponse
 *   PUT    /fee-types/{id}                         (ADMIN) -> FeeTypeResponse
 *   DELETE /fee-types/{id}                         (ADMIN) ngừng áp dụng (xoá mềm)
 *   GET    /fee-campaigns?year=&month=&feeTypeId=  -> FeeCampaignResponse[]
 *   POST   /fee-campaigns                          -> FeeCampaignResponse
 *   PUT    /fee-campaigns/{id}                     -> FeeCampaignResponse
 *   DELETE /fee-campaigns/{id}                     chỉ xoá được đợt chưa có công nợ
 *   POST   /fee-campaigns/{id}/generate-payments   -> { generatedCount, skippedCount, message }
 *   GET    /payments?campaignId=                   -> PaymentResponse[] (xem chi tiết đợt thu)
 */

/** Bỏ các tham số lọc rỗng: backend trả 400 khi nhận year= / month= rỗng. */
const cleanParams = (params = {}) =>
    Object.fromEntries(Object.entries(params).filter(([, v]) => v !== null && v !== undefined && v !== ''));

// ---------- Mock: giữ dữ liệu trong bộ nhớ, mất khi tải lại trang ----------

/** Dùng chung với paymentApi (mock) để công nợ sinh ở đây hiện ở trang Thu phí. */
export const feeMockStore = {
    feeTypes: structuredClone(mockFeeTypes),
    campaigns: structuredClone(mockFeeCampaigns),
    payments: structuredClone(mockPayments),
};
const nextId = (list) => Math.max(0, ...list.map((i) => i.id)) + 1;
const normalizeName = (name) => name.trim().replace(/\s+/g, ' ').toLowerCase();

function mockSaveFeeType(id, request) {
    const duplicate = feeMockStore.feeTypes.some((f) => f.id !== id && normalizeName(f.name) === normalizeName(request.name));
    if (duplicate) return mockError(400, 'Tên loại phí đã tồn tại');
    if (request.category === 'GUI_XE' && !id && !request.parkingVehicleType) {
        return mockError(400, 'Loại phí gửi xe phải chọn loại xe', { parkingVehicleType: 'Vui lòng chọn loại xe' });
    }
    const current = feeMockStore.feeTypes.find((f) => f.id === id);
    const linked = id && feeMockStore.campaigns.some((c) => c.feeTypeId === id);
    if (linked && current.category !== request.category) {
        return mockError(409, 'Loại phí đã có đợt thu, không thể đổi nhóm phí');
    }
    const feeType = {
        ...current,
        ...request,
        name: request.name.trim(),
        parkingVehicleType:
            request.category !== 'GUI_XE' ? null : request.parkingVehicleType ?? current?.parkingVehicleType ?? null,
        isActive: request.isActive ?? current?.isActive ?? true,
        id: id ?? nextId(feeMockStore.feeTypes),
    };
    feeMockStore.feeTypes = id ? feeMockStore.feeTypes.map((f) => (f.id === id ? feeType : f)) : [...feeMockStore.feeTypes, feeType];
    return mockDelay(feeType);
}

function mockSaveCampaign(id, request) {
    const feeType = feeMockStore.feeTypes.find((f) => f.id === request.feeTypeId);
    const current = feeMockStore.campaigns.find((c) => c.id === id);
    if (!feeType) return mockError(404, 'Không tìm thấy loại phí');
    if (current && current.feeTypeId !== request.feeTypeId) return mockError(400, 'Không được đổi loại phí của đợt thu');
    if (!current && !feeType.isActive) return mockError(400, 'Loại phí đã ngừng áp dụng');
    if (!current && feeType.category === 'GUI_XE' && !feeType.parkingVehicleType) {
        return mockError(409, 'Loại phí gửi xe chưa phân loại xe, cần cập nhật loại phí trước');
    }
    const user = mockUsers.find((u) => u.username === getCurrentUser()?.username) ?? mockUsers[0];
    const campaign = {
        ...(current ?? {
            id: nextId(feeMockStore.campaigns),
            unitPrice: feeType.unitPrice,
            createdById: user.id,
            createdByName: user.fullName,
            createdAt: new Date().toISOString().slice(0, 19),
        }),
        ...request,
        title: request.title.trim(),
        feeTypeName: feeType.name,
        feeCategory: feeType.category,
        parkingVehicleType: feeType.parkingVehicleType,
    };
    feeMockStore.campaigns = current ? feeMockStore.campaigns.map((c) => (c.id === id ? campaign : c)) : [...feeMockStore.campaigns, campaign];
    return mockDelay(campaign);
}

function mockGeneratePayments(id) {
    const campaign = feeMockStore.campaigns.find((c) => c.id === id);
    if (campaign.feeCategory === 'TU_NGUYEN') return mockError(400, 'Đợt thu tự nguyện không sinh công nợ');
    let generated = 0;
    let skipped = 0;
    mockApartments
        .filter((a) => a.status === 'OCCUPIED')
        .forEach((apt) => {
            if (feeMockStore.payments.some((p) => p.campaignId === id && p.apartmentId === apt.id)) {
                skipped += 1;
                return;
            }
            // Mock không có dữ liệu xe: coi mỗi căn có 1 xe đúng loại.
            const amountDue = campaign.feeCategory === 'BAT_BUOC' ? Math.round(apt.areaM2 * campaign.unitPrice) : campaign.unitPrice;
            feeMockStore.payments.push({
                id: nextId(feeMockStore.payments), apartmentId: apt.id, apartmentCode: apt.apartmentCode,
                campaignId: id, campaignTitle: campaign.title, amountDue, amountPaid: 0, status: 'CHUA_NOP',
                paymentDate: null, payerName: null, note: null,
            });
            generated += 1;
        });
    return mockDelay({ campaignId: id, campaignTitle: campaign.title, generatedCount: generated, skippedCount: skipped, message: `Đã sinh công nợ cho ${generated} căn hộ.` });
}

// ---------- Loại phí ----------

export function getFeeTypes(params) {
    if (!USE_MOCK) return axiosClient.get('/fee-types', { params: cleanParams(params) });
    const { category, activeOnly } = params ?? {};
    return mockDelay(feeMockStore.feeTypes.filter((f) => (!category || f.category === category) && (!activeOnly || f.isActive)));
}

export function createFeeType(data) {
    return USE_MOCK ? mockSaveFeeType(null, data) : axiosClient.post('/fee-types', data);
}

export function updateFeeType(id, data) {
    return USE_MOCK ? mockSaveFeeType(id, data) : axiosClient.put(`/fee-types/${id}`, data);
}

export function deactivateFeeType(id) {
    if (!USE_MOCK) return axiosClient.delete(`/fee-types/${id}`);
    feeMockStore.feeTypes = feeMockStore.feeTypes.map((f) => (f.id === id ? { ...f, isActive: false } : f));
    return mockDelay(null);
}

// ---------- Đợt thu ----------

export function getFeeCampaigns(params) {
    if (!USE_MOCK) return axiosClient.get('/fee-campaigns', { params: cleanParams(params) });
    const { year, month, feeTypeId } = params ?? {};
    return mockDelay(
        feeMockStore.campaigns.filter(
            (c) => (!year || c.billingYear === year) && (!month || c.billingMonth === month) && (!feeTypeId || c.feeTypeId === feeTypeId)
        )
    );
}

export function createFeeCampaign(data) {
    return USE_MOCK ? mockSaveCampaign(null, data) : axiosClient.post('/fee-campaigns', data);
}

export function updateFeeCampaign(id, data) {
    return USE_MOCK ? mockSaveCampaign(id, data) : axiosClient.put(`/fee-campaigns/${id}`, data);
}

export function deleteFeeCampaign(id) {
    if (!USE_MOCK) return axiosClient.delete(`/fee-campaigns/${id}`);
    if (feeMockStore.payments.some((p) => p.campaignId === id)) return mockError(400, 'Đợt thu đã có công nợ, không thể xoá');
    feeMockStore.campaigns = feeMockStore.campaigns.filter((c) => c.id !== id);
    return mockDelay(null);
}

export function generatePayments(id) {
    return USE_MOCK ? mockGeneratePayments(id) : axiosClient.post(`/fee-campaigns/${id}/generate-payments`);
}

export function getCampaignPayments(campaignId) {
    if (!USE_MOCK) return axiosClient.get('/payments', { params: { campaignId } });
    return mockDelay(feeMockStore.payments.filter((p) => p.campaignId === campaignId));
}
