import { Navigate, Route, Routes } from 'react-router-dom';
import MainLayout from '../components/MainLayout';
import ComingSoonPage from '../pages/ComingSoonPage';
import DashboardPage from '../pages/DashboardPage';
import ErrorPage from '../pages/ErrorPage';
import LoginPage from '../pages/LoginPage';
import ProtectedRoute from './ProtectedRoute';

/**
 * Khai báo toàn bộ đường dẫn của ứng dụng.
 *
 * Quy ước làm việc nhóm: mỗi chức năng đã có sẵn 1 dòng dùng ComingSoonPage.
 * Làm xong trang nào thì CHỈ SỬA DÒNG CỦA TRANG ĐÓ (thay ComingSoonPage bằng trang thật)
 * và thêm import ở trên. Tên menu, icon, quyền truy cập khai báo trong menuConfig.jsx.
 */
export default function AppRoutes() {
    return (
        <Routes>
            <Route path="/login" element={<LoginPage />} />

            <Route element={<ProtectedRoute />}>
                <Route element={<MainLayout />}>
                    <Route path="/" element={<Navigate to="/dashboard" replace />} />
                    <Route path="/dashboard" element={<DashboardPage />} />

                    {/* v1.0: Căn hộ, nhân khẩu */}
                    <Route path="/apartments" element={<ComingSoonPage title="Căn hộ" />} />
                    <Route path="/residents" element={<ComingSoonPage title="Nhân khẩu" />} />

                    {/* v1.0: Khoản thu, thu phí */}
                    <Route path="/fee-types" element={<ComingSoonPage title="Khoản thu" />} />
                    <Route path="/fee-campaigns" element={<ComingSoonPage title="Đợt thu" />} />
                    <Route path="/payments" element={<ComingSoonPage title="Thu phí" />} />

                    {/* v2.0: Gửi xe, tiện ích */}
                    <Route path="/vehicles" element={<ComingSoonPage title="Gửi xe" />} />
                    <Route path="/utility-bills" element={<ComingSoonPage title="Điện, nước, internet" />} />

                    {/* Quản trị */}
                    <Route path="/users" element={<ComingSoonPage title="Tài khoản" />} />

                    <Route path="*" element={<ErrorPage status={404} />} />
                </Route>
            </Route>
        </Routes>
    );
}
