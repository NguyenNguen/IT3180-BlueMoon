import client from './client';

export const apartmentApi = {
    getAll: (params) => client.get('/apartments', { params }),
    getById: (id) => client.get(`/apartments/${id}`),
    create: (data) => client.post('/apartments', data),
    update: (id, data) => client.patch(`/apartments/${id}`, data),
    getResidencyEvents: (id, params) => client.get(`/apartments/${id}/residency-events`, { params }),
};

export default apartmentApi;
