import axiosClient, { USE_MOCK } from './axiosClient';
import { mockDelay, mockError, mockUsers } from './mockData';
import { clearAuth, saveToken, saveUser } from '../utils/auth';

/*
 * API xác thực, theo AuthController / ProfileController của backend:
 *   POST /auth/login  { username, password }  -> { token }
 *   GET  /auth/me                              -> { id, username, fullName, email, phone }
 */

function mockLogin(username, password) {
    // Mock: chấp nhận mọi mật khẩu cho các tài khoản trong seed_data.sql
    const user = mockUsers.find((u) => u.username === username);
    if (!user || !password) return mockError(401, 'Tên đăng nhập hoặc mật khẩu không đúng');
    if (!user.isActive) return mockError(401, 'Tài khoản đã bị vô hiệu hoá');
    return mockDelay({ token: `mock-token-${user.username}` });
}

function mockGetProfile() {
    const username = localStorage.getItem('token')?.replace('mock-token-', '');
    const { id, fullName, email, phone, role } = mockUsers.find((u) => u.username === username);
    // role: backend chưa trả về, mock có sẵn để thử phân quyền menu
    return mockDelay({ id, username, fullName, email, phone, role });
}

export function getProfile() {
    return USE_MOCK ? mockGetProfile() : axiosClient.get('/auth/me');
}

/**
 * Đăng nhập: lấy token, lưu lại, rồi gọi /auth/me để lấy thông tin người dùng.
 * Trả về profile; nếu bước nào lỗi thì xoá phiên dở dang và ném lỗi ra cho LoginPage.
 */
function extractRoleFromToken(token) {
    try {
        if (!token || !token.includes('.')) return undefined;
        const payload = JSON.parse(atob(token.split('.')[1]));
        const raw = payload.role || payload.roles?.[0] || payload.authorities?.[0];
        return typeof raw === 'string' ? raw.replace(/^ROLE_/, '') : undefined;
    } catch {
        return undefined;
    }
}

export async function login(username, password) {
    clearAuth();
    const { token } = USE_MOCK
        ? await mockLogin(username, password)
        : await axiosClient.post('/auth/login', { username, password });
    saveToken(token);
    try {
        const profile = await getProfile();
        if (!profile.role) {
            profile.role = extractRoleFromToken(token);
        }
        saveUser(profile);
        return profile;
    } catch (error) {
        clearAuth();
        throw error;
    }
}
