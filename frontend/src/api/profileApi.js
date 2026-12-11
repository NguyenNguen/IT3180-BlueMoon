import client from './client';

export const profileApi = {
    getMe: () => client.get('/auth/me'),
    updateMe: (data) => client.patch('/auth/me', data),
    changePassword: (data) => client.post('/auth/me/change-password', data),
};

export default profileApi;
