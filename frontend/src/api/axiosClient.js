import axios from 'axios';
import { clearAuth } from '../utils/auth';

/**
 * Bật/tắt dữ liệu giả. Mặc định dùng mock cho tới khi backend xong.
 * Tắt bằng cách tạo file frontend/.env.local với dòng: VITE_USE_MOCK=false
 */
export const USE_MOCK = import.meta.env.VITE_USE_MOCK !== 'false';

/**
 * Pre-configured Axios HTTP client instance for communicating with the BlueMoon Spring Boot REST API.
 * Sets the base URL and default JSON headers for all outgoing requests.
 */
const axiosClient = axios.create({
    baseURL: 'http://localhost:8080/api',
    headers: {
        'Content-Type': 'application/json',
    },
});

/**
 * Request interceptor that automatically attaches the JWT Bearer token
 * from localStorage to the Authorization header of every outgoing request.
 */
axiosClient.interceptors.request.use((config) => {
    const token = localStorage.getItem('token');
    if (token) {
        config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
});

/**
 * Các request mà 401 nghĩa là "sai mật khẩu" chứ không phải phiên hết hạn:
 * đăng nhập sai, và đổi mật khẩu với mật khẩu hiện tại sai. Form tự báo lỗi, không đăng xuất.
 */
const PASSWORD_CHECK_URLS = ['/auth/login', '/auth/me/change-password'];

/**
 * Response interceptor: trả thẳng body (response.data) cho các hàm api,
 * và khi token hết hạn / không hợp lệ (401) thì xoá phiên và quay về trang đăng nhập.
 */
axiosClient.interceptors.response.use(
    (response) => response.data,
    (error) => {
        const isPasswordCheck = PASSWORD_CHECK_URLS.some((url) => error.config?.url?.includes(url));
        if (error.response?.status === 401 && !isPasswordCheck) {
            clearAuth();
            window.location.href = '/login';
        }
        return Promise.reject(error);
    }
);

/**
 * Lấy câu thông báo lỗi tiếng Việt từ ErrorResponse của backend
 * ({ timestamp, status, error, message, path, fieldErrors }).
 */
export function getErrorMessage(error, fallback = 'Đã có lỗi xảy ra, vui lòng thử lại') {
    if (error?.response?.data?.message) return error.response.data.message;
    if (error?.request && !error?.response) return 'Không kết nối được tới máy chủ';
    return fallback;
}

/**
 * Chuyển fieldErrors của backend thành dạng dùng được cho form.setFields() của Ant Design.
 * Backend trả fieldErrors dạng object { tenTruong: 'thông báo' }.
 */
export function getFieldErrors(error) {
    const fieldErrors = error?.response?.data?.fieldErrors;
    if (!fieldErrors) return [];
    return Object.entries(fieldErrors).map(([name, message]) => ({ name, errors: [message] }));
}

export default axiosClient;
