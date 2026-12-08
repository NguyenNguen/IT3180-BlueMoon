import { Navigate, Outlet, useLocation } from 'react-router-dom';
import ErrorPage from '../pages/ErrorPage';
import { hasRole, isAuthenticated } from '../utils/auth';
import { MENU_ITEMS } from './menuConfig';

/**
 * Bọc các route cần đăng nhập.
 * - Chưa đăng nhập: chuyển về /login, nhớ trang đang định vào để quay lại sau khi đăng nhập.
 * - Sai quyền: hiện trang 403. Quyền của từng trang lấy từ `roles` trong menuConfig.jsx,
 *   nên khi thêm trang mới không cần khai báo quyền ở đây.
 */
export default function ProtectedRoute() {
    const location = useLocation();

    if (!isAuthenticated()) {
        return <Navigate to="/login" replace state={{ from: location.pathname }} />;
    }

    const menuItem = MENU_ITEMS.find((item) => location.pathname.startsWith(item.path));
    if (menuItem && !hasRole(menuItem.roles)) {
        return <ErrorPage status={403} />;
    }

    return <Outlet />;
}
