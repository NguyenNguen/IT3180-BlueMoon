import { Layout, Menu } from 'antd';
import { useLocation, useNavigate } from 'react-router-dom';
import { MENU_ITEMS } from '../routes/menuConfig';
import { hasRole } from '../utils/auth';

const { Sider } = Layout;

export default function Sidebar({ collapsed, onCollapse }) {
    const navigate = useNavigate();
    const location = useLocation();

    const items = MENU_ITEMS.filter((item) => hasRole(item.roles)).map((item) => ({
        key: item.path,
        icon: item.icon,
        label: item.label,
    }));

    // Giữ mục menu sáng cả khi ở trang con, vd /apartments/3 vẫn sáng "Căn hộ"
    const selectedKey = MENU_ITEMS.find((item) => location.pathname.startsWith(item.path))?.path;

    return (
        <Sider collapsible collapsed={collapsed} onCollapse={onCollapse} width={220} theme="dark">
            <div className="sidebar-logo">{collapsed ? 'BM' : 'BlueMoon'}</div>
            <Menu
                theme="dark"
                mode="inline"
                selectedKeys={selectedKey ? [selectedKey] : []}
                items={items}
                onClick={({ key }) => navigate(key)}
            />
        </Sider>
    );
}
