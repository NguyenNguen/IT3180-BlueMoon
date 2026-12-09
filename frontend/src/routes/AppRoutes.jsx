import { Navigate, Route, Routes } from 'react-router-dom';
import MainLayout from '../components/MainLayout';
import ApartmentsPage from '../pages/ApartmentsPage';
import ComingSoonPage from '../pages/ComingSoonPage';
import DashboardPage from '../pages/DashboardPage';
import ErrorPage from '../pages/ErrorPage';
import FeeCampaignsPage from '../pages/FeeCampaignsPage';
import FeeTypesPage from '../pages/FeeTypesPage';
import LoginPage from '../pages/LoginPage';
import PaymentsPage from '../pages/PaymentsPage';
import ResidentsPage from '../pages/ResidentsPage';
import UsersPage from '../pages/UsersPage';
import UtilityBillsPage from '../pages/UtilityBillsPage';
import VehiclesPage from '../pages/VehiclesPage';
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
                    <Route path="/apartments" element={<ApartmentsPage />} />
                    <Route path="/residents" element={<ResidentsPage />} />

                    {/* v1.0: Khoản thu, thu phí */}
                    <Route path="/fee-types" element={<FeeTypesPage />} />
                    <Route path="/fee-campaigns" element={<FeeCampaignsPage />} />
                    <Route path="/payments" element={<PaymentsPage />} />

                    {/* v2.0: Gửi xe, tiện ích */}
                    <Route path="/vehicles" element={<VehiclesPage />} />
                    <Route path="/utility-bills" element={<UtilityBillsPage />} />

                    {/* Quản trị */}
                    <Route path="/users" element={<UsersPage />} />

                    <Route path="*" element={<ErrorPage status={404} />} />
                </Route>
            </Route>
        </Routes>
    );
}
