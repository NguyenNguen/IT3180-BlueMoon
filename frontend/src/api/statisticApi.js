import axiosClient, { USE_MOCK } from './axiosClient';
import { mockApartments, mockDelay, mockError } from './mockData';

/*
 * API Luồng 6 — thống kê (docs/integration/flow6-statistics.md). ADMIN, MANAGER, ACCOUNTANT.
 *   GET /statistics/dashboard?year=&month=                     -> DashboardStatisticResponse (tháng phải kèm năm)
 *   GET /statistics/debts?campaignId=&year=&month=&status=&apartmentCode=
 *                                                              -> DebtStatisticResponse (BAT_BUOC + GUI_XE;
 *                                                                 status UNPAID = mọi dòng chưa tất toán)
 *   GET /statistics/contributions?year=                        -> ContributionStatisticResponse[] (đợt TU_NGUYEN)
 *   GET /statistics/contributions/{campaignId}                 -> ContributionStatisticResponse
 *   GET /statistics/utilities?year=&month=&utilityType=&status= -> UtilityStatisticResponse
 *   GET /statistics/apartments/{apartmentId}                   -> ApartmentFinancialSummaryResponse
 */

const cleanParams = (params = {}) =>
    Object.fromEntries(Object.entries(params).filter(([, v]) => v !== null && v !== undefined && v !== ''));

// ---------- Mock (số liệu tĩnh, đủ để xem giao diện khi chưa có backend) ----------

const mockDebtItems = [
    { paymentId: 1, apartmentId: 2, apartmentCode: 'P601', ownerName: 'Nguyễn Minh Quân', campaignId: 1, campaignTitle: 'Phí quản lý tháng 11/2026', feeCategory: 'BAT_BUOC', billingMonth: 11, billingYear: 2026, dueDate: '2026-11-15', amountDue: 1260000, amountPaid: 0, amountRemaining: 1260000, status: 'CHUA_NOP' },
    { paymentId: 2, apartmentId: 3, apartmentCode: 'P1002', ownerName: 'Trần Văn Nam', campaignId: 2, campaignTitle: 'Phí gửi xe tháng 12/2026', feeCategory: 'GUI_XE', billingMonth: 12, billingYear: 2026, dueDate: '2026-12-20', amountDue: 1200000, amountPaid: 500000, amountRemaining: 700000, status: 'NOP_MOT_PHAN' },
];

const mockContribution = {
    campaignId: 5,
    campaignTitle: 'Ủng hộ đồng bào bão lũ 2026',
    participatingApartments: 2,
    totalCollected: 800000,
    billingYear: 2026,
    startDate: '2026-10-01',
    dueDate: '2026-12-31',
    details: [
        { paymentId: 10, apartmentId: 2, apartmentCode: 'P601', ownerName: 'Nguyễn Minh Quân', amountPaid: 500000, payerName: 'Nguyễn Minh Quân', paymentDate: '2026-10-05T09:00:00', collectedByName: 'Kế toán', note: null },
        { paymentId: 11, apartmentId: 3, apartmentCode: 'P1002', ownerName: 'Trần Văn Nam', amountPaid: 300000, payerName: 'Trần Văn Nam', paymentDate: '2026-10-07T15:30:00', collectedByName: 'Kế toán', note: null },
    ],
};

function mockDashboard({ month, year } = {}) {
    const now = new Date();
    const seed = (month ?? now.getMonth() + 1) * 7;
    return {
        totalApartments: mockApartments.length,
        occupiedApartments: mockApartments.filter((a) => a.status === 'OCCUPIED').length,
        vacantApartments: mockApartments.filter((a) => a.status === 'VACANT').length,
        totalResidents: 12,
        activeResidents: 11,
        permanentResidents: 8,
        temporaryResidents: 3,
        absentResidents: 1,
        totalVehicles: 3,
        activeVehicles: 2,
        motorbikeCount: 1,
        carCount: 1,
        billingMonth: month ?? now.getMonth() + 1,
        billingYear: year ?? now.getFullYear(),
        totalAmountDue: 25000000,
        totalAmountPaid: 18500000,
        unpaidPaymentCount: 2,
        currentMonthAmountDue: 4000000 + seed * 10000,
        currentMonthAmountPaid: 2500000 + seed * 15000,
        currentMonthUnpaidCount: 2,
        utilityTotalAmount: 1250000,
        utilityPaidAmount: 850000,
        utilityUnpaidAmount: 400000,
        utilityUnpaidCount: 2,
    };
}

function mockUtilities({ month, year } = {}) {
    const byType = [
        { utilityType: 'DIEN', totalBills: 1, paidBills: 1, unpaidBills: 0, totalAmount: 850000, paidAmount: 850000, unpaidAmount: 0 },
        { utilityType: 'NUOC', totalBills: 1, paidBills: 0, unpaidBills: 1, totalAmount: 180000, paidAmount: 0, unpaidAmount: 180000 },
        { utilityType: 'INTERNET', totalBills: 1, paidBills: 0, unpaidBills: 1, totalAmount: 220000, paidAmount: 0, unpaidAmount: 220000 },
    ];
    return { billingMonth: month, billingYear: year, totalBills: 3, paidBills: 1, unpaidBills: 2, totalAmount: 1250000, paidAmount: 850000, unpaidAmount: 400000, byType, items: [] };
}

function mockDebts() {
    const sum = (key) => mockDebtItems.reduce((s, d) => s + d[key], 0);
    return {
        totalRecords: mockDebtItems.length,
        paidCount: 0,
        partialCount: 1,
        unpaidCount: 1,
        totalAmountDue: sum('amountDue'),
        totalAmountPaid: sum('amountPaid'),
        totalRemaining: sum('amountRemaining'),
        collectionRate: Math.round((10000 * sum('amountPaid')) / sum('amountDue')) / 100,
        completedItems: [],
        debtItems: mockDebtItems,
    };
}

function mockApartmentSummary(apartmentId) {
    const apartment = mockApartments.find((a) => a.id === apartmentId);
    if (!apartment) return mockError(404, 'Không tìm thấy căn hộ');
    const unpaidFees = mockDebtItems.filter((d) => d.apartmentId === apartmentId);
    const voluntaryContributions = mockContribution.details.filter((d) => d.apartmentId === apartmentId);
    return mockDelay({
        apartmentId,
        apartmentCode: apartment.apartmentCode,
        floor: apartment.floor,
        areaM2: apartment.areaM2,
        status: apartment.status,
        ownerName: apartment.ownerName,
        ownerPhone: apartment.ownerPhone,
        activeMotorbikeCount: 1,
        activeCarCount: 0,
        totalFeeDebt: unpaidFees.reduce((s, d) => s + d.amountRemaining, 0),
        totalUtilityDebt: 0,
        totalVoluntaryContributed: voluntaryContributions.reduce((s, d) => s + d.amountPaid, 0),
        unpaidFees,
        unpaidUtilities: [],
        voluntaryContributions,
    });
}

// ---------- API ----------

export function getDashboardStatistics(params) {
    return USE_MOCK ? mockDelay(mockDashboard(params)) : axiosClient.get('/statistics/dashboard', { params: cleanParams(params) });
}

export function getDebtStatistics(params) {
    return USE_MOCK ? mockDelay(mockDebts(params)) : axiosClient.get('/statistics/debts', { params: cleanParams(params) });
}

export function getContributionStatistics(params) {
    return USE_MOCK
        ? mockDelay([mockContribution])
        : axiosClient.get('/statistics/contributions', { params: cleanParams(params) });
}

export function getContributionDetail(campaignId) {
    return USE_MOCK ? mockDelay(mockContribution) : axiosClient.get(`/statistics/contributions/${campaignId}`);
}

export function getUtilityStatistics(params) {
    return USE_MOCK ? mockDelay(mockUtilities(params)) : axiosClient.get('/statistics/utilities', { params: cleanParams(params) });
}

export function getApartmentFinancialSummary(apartmentId) {
    return USE_MOCK ? mockApartmentSummary(apartmentId) : axiosClient.get(`/statistics/apartments/${apartmentId}`);
}
