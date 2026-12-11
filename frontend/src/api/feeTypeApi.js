import client from './client';

export const feeTypeApi = {
    getAll: (params) => client.get('/fee-types', { params }),
    getById: (id) => client.get(`/fee-types/${id}`),
    create: (data) => client.post('/fee-types', data),
    update: (id, data) => client.put(`/fee-types/${id}`, data),
    delete: (id) => client.delete(`/fee-types/${id}`),
};

export default feeTypeApi;
