import axiosClient, { USE_MOCK } from './axiosClient';
import { mockDelay, mockError, mockUsers } from './mockData';
import { clearAuth, getCurrentUser, saveToken, saveUser } from '../utils/auth';

/*
 * API Luồng 1 — tài khoản (docs/integration/flow1-account.md):
 *   POST /auth/register                 { username, password, fullName } -> 202 { username } (chờ ADMIN duyệt)
 *   POST /auth/login                    { username, password }           -> { token }
 *   GET  /auth/me                                                        -> { id, username, fullName, email, phone }
 *   PATCH /auth/me                      { fullName?, email?, phone? }    -> ProfileResponse
 *   POST /auth/me/change-password       { currentPassword, newPassword } -> 204
 *   GET  /admin/users/pending?page=&size=   (ADMIN) -> { items: [{ id, username, fullName }], page, size, totalElements }
 *   POST /admin/users/{id}/approval     { role } (ADMIN) -> 204
 *   GET  /admin/users?page=&size=       (ADMIN) -> { items: [{ id, username, fullName, email, phone, role, active }], ... }
 *   POST /admin/users/{id}/lock         (ADMIN) -> 204 (400 nếu tự khóa chính mình)
 *   POST /admin/users/{id}/unlock       (ADMIN) -> 204
 */

// ---------- Mock: giữ dữ liệu trong bộ nhớ, mất khi tải lại trang ----------

const store = { users: structuredClone(mockUsers) };
const currentMockUser = () => store.users.find((u) => u.username === localStorage.getItem('token')?.replace('mock-token-', ''));
const toProfile = ({ id, username, fullName, email, phone }) => ({ id, username, fullName, email, phone });

function mockLogin(username, password) {
    // Mock: chấp nhận mọi mật khẩu cho các tài khoản đã kích hoạt
    const user = store.users.find((u) => u.username === username);
    if (!user || !password || !user.isActive) return mockError(401, 'Tên đăng nhập hoặc mật khẩu không đúng');
    return mockDelay({ token: `mock-token-${user.username}` });
}

function mockRegister({ username, fullName }) {
    if (store.users.some((u) => u.username.toLowerCase() === username.toLowerCase())) {
        return mockError(409, 'Tên đăng nhập đã tồn tại');
    }
    const id = Math.max(...store.users.map((u) => u.id)) + 1;
    store.users.push({ id, username, fullName, email: null, phone: null, role: null, isActive: false });
    return mockDelay({ username });
}

function mockUpdateProfile(data) {
    const user = currentMockUser();
    if (data.email && store.users.some((u) => u.id !== user.id && u.email?.toLowerCase() === data.email.toLowerCase())) {
        return mockError(409, 'Email đã được sử dụng');
    }
    Object.assign(user, data);
    return mockDelay(toProfile(user));
}

function mockPendingAccounts({ page = 0, size = 20 } = {}) {
    const pending = store.users.filter((u) => !u.role && !u.isActive).map(({ id, username, fullName }) => ({ id, username, fullName }));
    return mockDelay({ items: pending.slice(page * size, (page + 1) * size), page, size, totalElements: pending.length });
}

function mockApprove(id, role) {
    const user = store.users.find((u) => u.id === id);
    if (!user) return mockError(404, 'Không tìm thấy tài khoản');
    if (user.role || user.isActive) return mockError(409, 'Tài khoản không ở trạng thái chờ duyệt');
    Object.assign(user, { role, isActive: true });
    return mockDelay(null);
}

function mockAccounts({ page = 0, size = 20 } = {}) {
    const accounts = store.users
        .filter((u) => u.role)
        .map(({ isActive, ...rest }) => ({ ...rest, active: Boolean(isActive) }));
    return mockDelay({ items: accounts.slice(page * size, (page + 1) * size), page, size, totalElements: accounts.length });
}

function mockSetActive(id, active) {
    const user = store.users.find((u) => u.id === id);
    if (!user) return mockError(404, 'Không tìm thấy tài khoản');
    if (active === false && user.username === currentMockUser()?.username) {
        return mockError(400, 'Không thể tự khóa tài khoản của chính mình.');
    }
    if (!user.role || Boolean(user.isActive) === active) {
        return mockError(409, active ? 'Tài khoản không ở trạng thái bị khóa.' : 'Tài khoản không ở trạng thái hoạt động.');
    }
    user.isActive = active;
    return mockDelay(null);
}

// ---------- Xác thực ----------

/**
 * Hồ sơ người đăng nhập. Backend không trả role; mock trả thêm role để thử phân quyền menu.
 */
export function getProfile() {
    if (!USE_MOCK) return axiosClient.get('/auth/me');
    const user = currentMockUser();
    return mockDelay({ ...toProfile(user), role: user.role });
}

/**
 * Đăng nhập: lấy token, lưu lại, rồi gọi /auth/me để lấy thông tin người dùng.
 * Trả về profile; nếu bước nào lỗi thì xoá phiên dở dang và ném lỗi ra cho LoginPage.
 */
export async function login(username, password) {
    const { token } = USE_MOCK
        ? await mockLogin(username, password)
        : await axiosClient.post('/auth/login', { username, password });
    saveToken(token);
    try {
        const profile = await getProfile();
        saveUser(profile);
        return profile;
    } catch (error) {
        clearAuth();
        throw error;
    }
}

/** Đăng ký: tài khoản mới chờ ADMIN duyệt và gán vai trò, chưa đăng nhập được ngay. */
export function register(data) {
    return USE_MOCK ? mockRegister(data) : axiosClient.post('/auth/register', data);
}

/** Cập nhật hồ sơ và đồng bộ lại thông tin hiển thị đã lưu (giữ nguyên role nếu có). */
export async function updateProfile(data) {
    const profile = USE_MOCK ? await mockUpdateProfile(data) : await axiosClient.patch('/auth/me', data);
    saveUser({ ...getCurrentUser(), ...profile });
    return profile;
}

export function changePassword(data) {
    return USE_MOCK ? mockDelay(null) : axiosClient.post('/auth/me/change-password', data);
}

// ---------- Quản trị tài khoản (ADMIN) ----------

export function getPendingAccounts(params) {
    return USE_MOCK ? mockPendingAccounts(params) : axiosClient.get('/admin/users/pending', { params });
}

export function approveAccount(id, role) {
    return USE_MOCK ? mockApprove(id, role) : axiosClient.post(`/admin/users/${id}/approval`, { role });
}

/** Tài khoản đã duyệt (đang hoạt động hoặc bị khóa). */
export function getAccounts(params) {
    return USE_MOCK ? mockAccounts(params) : axiosClient.get('/admin/users', { params });
}

export function lockAccount(id) {
    return USE_MOCK ? mockSetActive(id, false) : axiosClient.post(`/admin/users/${id}/lock`);
}

export function unlockAccount(id) {
    return USE_MOCK ? mockSetActive(id, true) : axiosClient.post(`/admin/users/${id}/unlock`);
}
