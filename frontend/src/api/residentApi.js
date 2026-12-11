import client from './client';

export const residentApi = {
    getAll: (params) => client.get('/residents', { params }),
    getById: (id) => client.get(`/residents/${id}`),
    create: (data) => client.post('/residents', data),
    update: (id, data) => client.patch(`/residents/${id}`, data),
    getDetails: (id) => client.get(`/residents/${id}/details`),
    updateDetails: (id, data) => client.patch(`/residents/${id}/details`, data),
    getResidencyEvents: (id, params) => client.get(`/residents/${id}/residency-events`, { params }),
    createResidencyEvent: (id, data) => client.post(`/residents/${id}/residency-events`, data),
};

export default residentApi;
