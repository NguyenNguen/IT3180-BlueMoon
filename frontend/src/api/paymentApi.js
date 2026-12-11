import client from './client';

export const paymentApi = {
    getAll: (params) => client.get('/payments', { params }),
    getById: (id) => client.get(`/payments/${id}`),
    pay: (data) => client.post('/payments/pay', data),
};

export default paymentApi;
