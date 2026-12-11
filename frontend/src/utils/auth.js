
/**
 * Lưu / đọc phiên đăng nhập trong localStorage.
 * 'token' được axiosClient đính kèm vào header Authorization.
 * 'user' giữ thông tin hiển thị (lấy từ GET /api/auth/me) và role để phân quyền menu, route.
 */

export function saveToken(token) {
    localStorage.setItem('token', token);
}

export function saveUser(user) {
    localStorage.setItem('user', JSON.stringify(user));
}

export function clearAuth() {
    localStorage.removeItem('token');
    localStorage.removeItem('user');
}

export function getCurrentUser() {
    try {
        return JSON.parse(localStorage.getItem('user'));
    } catch {
        return null;
    }
}

export function isAuthenticated() {
    return Boolean(localStorage.getItem('token')) && Boolean(getCurrentUser());
}

/**
 * Kiểm tra user hiện tại có thuộc một trong các role không. roles rỗng = mọi role đều được.
 *
 * Lưu ý: hiện GET /api/auth/me của backend CHƯA trả về role. Khi chưa biết role thì tạm cho qua
 * (frontend chỉ ẩn/hiện menu; backend vẫn chặn bằng @PreAuthorize và trả 403).
 */
export function hasRole(roles) {
    if (!roles || roles.length === 0) return true;
    const role = getCurrentUser()?.role;
    if (!role) return true;
    return roles.includes(role);
}
