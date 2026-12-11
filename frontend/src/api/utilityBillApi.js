import client from './client';

export const utilityBillApi = {
    getAll: (params) => client.get('/utility-bills', { params }),
    getById: (id) => client.get(`/utility-bills/${id}`),
    create: (data) => client.post('/utility-bills', data),
    createBatch: (data) => client.post('/utility-bills/batch', data),
    update: (id, data) => client.put(`/utility-bills/${id}`, data),
    pay: (id, data) => client.put(`/utility-bills/${id}/pay`, data),
    delete: (id) => client.delete(`/utility-bills/${id}`),
};

export default utilityBillApi;
