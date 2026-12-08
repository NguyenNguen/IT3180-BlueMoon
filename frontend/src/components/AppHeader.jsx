import { LogoutOutlined, UserOutlined } from '@ant-design/icons';
import { Avatar, Dropdown, Layout, Space, Typography } from 'antd';
import { useNavigate } from 'react-router-dom';
import { ROLE } from '../utils/enums';
import { clearAuth, getCurrentUser } from '../utils/auth';
import EnumTag from './EnumTag';

const { Header } = Layout;

export default function AppHeader() {
    const navigate = useNavigate();
    const user = getCurrentUser();

    const handleMenuClick = ({ key }) => {
        if (key === 'logout') {
            clearAuth();
            navigate('/login', { replace: true });
        }
    };

    return (
        <Header className="app-header">
            <Typography.Title level={5} style={{ margin: 0 }}>
                Hệ thống quản lý thu phí chung cư BlueMoon
            </Typography.Title>
            <Dropdown
                menu={{
                    items: [{ key: 'logout', icon: <LogoutOutlined />, label: 'Đăng xuất' }],
                    onClick: handleMenuClick,
                }}
            >
                <Space style={{ cursor: 'pointer' }}>
                    <Avatar icon={<UserOutlined />} />
                    <span>{user?.fullName}</span>
                    <EnumTag map={ROLE} value={user?.role} />
                </Space>
            </Dropdown>
        </Header>
    );
}
