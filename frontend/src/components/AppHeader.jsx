import { BellOutlined, LogoutOutlined, UserOutlined } from '@ant-design/icons';
import { Avatar, Badge, Button, Dropdown, Layout, Space, Tag, Tooltip, Typography, message } from 'antd';
import { useNavigate } from 'react-router-dom';
import { clearAuth, getCurrentUser } from '../utils/auth';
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
                <Tooltip title="Thông báo">
                    <Badge count={3} size="small">
                        <Button
                            type="text"
                            shape="circle"
                            icon={<BellOutlined style={{ fontSize: 18, color: 'var(--bm-text-secondary)' }} />}
                            onClick={() => message.info('Bạn có 3 thông báo mới về đợt thu tháng 12')}
                        />
                    </Badge>
                </Tooltip>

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
