import client from './client';

export const feeCampaignApi = {
    getAll: (params) => client.get('/fee-campaigns', { params }),
    getById: (id) => client.get(`/fee-campaigns/${id}`),
    create: (data) => client.post('/fee-campaigns', data),
    update: (id, data) => client.put(`/fee-campaigns/${id}`, data),
    delete: (id) => client.delete(`/fee-campaigns/${id}`),
    generatePayments: (id) => client.post(`/fee-campaigns/${id}/generate-payments`),
};

export default feeCampaignApi;
