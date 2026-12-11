import client from './client';

export const accountAdminApi = {
    getPendingUsers: () => client.get('/admin/users/pending'),
    approveUser: (id, data) => client.post(`/admin/users/${id}/approval`, data),
    lockUser: (id, data) => client.post(`/admin/users/${id}/lock`, data),
};

export default accountAdminApi;
