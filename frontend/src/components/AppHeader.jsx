import { LogoutOutlined, UserOutlined } from '@ant-design/icons';
import { Avatar, Dropdown, Layout, Space, Tag, Typography } from 'antd';
import { useNavigate } from 'react-router-dom';
import DueCampaignsBell from './DueCampaignsBell';
import { clearAuth, getCurrentUser, hasRole } from '../utils/auth';
import { ROLE } from '../utils/enums';

const { Header } = Layout;

export default function AppHeader() {
    const navigate = useNavigate();
    const user = getCurrentUser();

    const handleMenuClick = ({ key }) => {
        if (key === 'profile') {
            navigate('/users');
        } else if (key === 'logout') {
            clearAuth();
            navigate('/login', { replace: true });
        }
    };

    const roleLabel = ROLE[user?.role]?.label || user?.role || 'Thành viên';

    return (
        <Header className="app-header">
            <Typography.Title
                level={5}
                style={{
                    margin: 0,
                    fontWeight: 600,
                    color: 'var(--bm-text-primary)',
                    letterSpacing: '-0.01em',
                }}
            >
                Hệ thống quản lý thu phí chung cư BlueMoon
            </Typography.Title>

            <Space size={16}>
                {/* Đợt thu chỉ ACCOUNTANT xem được nên chỉ hiện chuông cho kế toán. */}
                {hasRole(['ACCOUNTANT']) && <DueCampaignsBell />}

                <Dropdown
                    menu={{
                        items: [
                            { key: 'profile', icon: <UserOutlined />, label: 'Hồ sơ cá nhân' },
                            { type: 'divider' },
                            { key: 'logout', icon: <LogoutOutlined />, label: 'Đăng xuất', danger: true },
                        ],
                        onClick: handleMenuClick,
                    }}
                    placement="bottomRight"
                >
                    <Space style={{ cursor: 'pointer', padding: '4px 8px', borderRadius: 8 }}>
                        <Avatar
                            icon={<UserOutlined />}
                            style={{ backgroundColor: 'rgba(30, 94, 255, 0.12)', color: 'var(--bm-primary)' }}
                        />
                        <Typography.Text strong style={{ color: 'var(--bm-text-primary)' }}>
                            {user?.fullName}
                        </Typography.Text>
                        <Tag color="blue" style={{ margin: 0, borderRadius: 6 }}>
                            {roleLabel}
                        </Tag>
                    </Space>
                </Dropdown>
            </Space>
        </Header>
    );
}
