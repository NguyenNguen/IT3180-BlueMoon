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
 */
export const MENU_ITEMS = [
    { path: '/dashboard', label: 'Tổng quan', icon: <DashboardOutlined /> },
    { path: '/apartments', label: 'Căn hộ', icon: <HomeOutlined /> },
    { path: '/residents', label: 'Nhân khẩu', icon: <TeamOutlined /> },
    { path: '/fee-types', label: 'Khoản thu', icon: <UnorderedListOutlined />, roles: ['ADMIN', 'MANAGER', 'ACCOUNTANT'] },
    { path: '/fee-campaigns', label: 'Đợt thu', icon: <FileTextOutlined />, roles: ['ADMIN', 'MANAGER', 'ACCOUNTANT'] },
    { path: '/payments', label: 'Thu phí', icon: <DollarOutlined />, roles: ['ADMIN', 'MANAGER', 'ACCOUNTANT'] },
    { path: '/vehicles', label: 'Gửi xe', icon: <CarOutlined /> },
    { path: '/utility-bills', label: 'Điện, nước, internet', icon: <ThunderboltOutlined />, roles: ['ADMIN', 'MANAGER', 'ACCOUNTANT'] },
    { path: '/users', label: 'Tài khoản', icon: <UserOutlined /> },
];
