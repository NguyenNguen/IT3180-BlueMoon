import client from './client';

export const vehicleApi = {
    getAll: (params) => client.get('/vehicles', { params }),
    getById: (id) => client.get(`/vehicles/${id}`),
    create: (data) => client.post('/vehicles', data),
    update: (id, data) => client.put(`/vehicles/${id}`, data),
    deactivate: (id) => client.patch(`/vehicles/${id}/deactivate`),
    delete: (id) => client.delete(`/vehicles/${id}`),
};

export default vehicleApi;
