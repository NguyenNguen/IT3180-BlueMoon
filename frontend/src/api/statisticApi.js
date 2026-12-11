import client from './client';

export const statisticApi = {
    getDashboard: (params) => client.get('/statistics/dashboard', { params }),
    getDebts: (params) => client.get('/statistics/debts', { params }),
    getContributions: (params) => client.get('/statistics/contributions', { params }),
    getContributionByCampaign: (campaignId, params) =>
        client.get(`/statistics/contributions/${campaignId}`, { params }),
    getUtilities: (params) => client.get('/statistics/utilities', { params }),
    getApartmentStatistics: (apartmentId, params) =>
        client.get(`/statistics/apartments/${apartmentId}`, { params }),
};

export default statisticApi;
