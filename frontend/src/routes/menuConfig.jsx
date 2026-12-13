import {
    CarOutlined,
    DashboardOutlined,
    DollarOutlined,
    FileTextOutlined,
    HomeOutlined,
    TeamOutlined,
    ThunderboltOutlined,
    UnorderedListOutlined,
    UserOutlined,
} from '@ant-design/icons';

/**
 * Danh sách chức năng trên menu trái. Sidebar và AppRoutes cùng đọc từ đây.
 * roles: các role được thấy/vào trang; bỏ trống = mọi role.
 *
 * Phân quyền: ADMIN quản trị tài khoản + loại phí; MANAGER quản lý căn hộ, cư dân, xe;
 * ACCOUNTANT lo đợt thu, thu tiền, hoá đơn tiện ích (căn hộ / cư dân / xe chỉ xem). Thống kê: cả ba.
 */
export const MENU_ITEMS = [
    { path: '/dashboard', label: 'Tổng quan', icon: <DashboardOutlined /> },
    { path: '/apartments', label: 'Căn hộ', icon: <HomeOutlined />, roles: ['MANAGER', 'ACCOUNTANT'] },
    { path: '/residents', label: 'Nhân khẩu', icon: <TeamOutlined />, roles: ['MANAGER', 'ACCOUNTANT'] },
    { path: '/fee-types', label: 'Khoản thu', icon: <UnorderedListOutlined />, roles: ['ADMIN', 'ACCOUNTANT'] },
    { path: '/fee-campaigns', label: 'Đợt thu', icon: <FileTextOutlined />, roles: ['ACCOUNTANT'] },
    { path: '/payments', label: 'Thu phí', icon: <DollarOutlined />, roles: ['ACCOUNTANT'] },
    { path: '/vehicles', label: 'Gửi xe', icon: <CarOutlined />, roles: ['MANAGER', 'ACCOUNTANT'] },
    { path: '/utility-bills', label: 'Điện, nước, internet', icon: <ThunderboltOutlined />, roles: ['ACCOUNTANT'] },
    { path: '/users', label: 'Tài khoản', icon: <UserOutlined /> },
];
