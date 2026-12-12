import { Layout, Menu } from 'antd';
import { useLocation, useNavigate } from 'react-router-dom';
import { MENU_ITEMS } from '../routes/menuConfig';
import { hasRole } from '../utils/auth';

const { Sider } = Layout;

const MENU_GROUPS = [
    { title: 'Tổng quan', paths: ['/dashboard'] },
    { title: 'Quản lý', paths: ['/apartments', '/residents'] },
    { title: 'Tài chính', paths: ['/fee-types', '/fee-campaigns', '/payments'] },
    { title: 'Dịch vụ', paths: ['/vehicles', '/utility-bills'] },
    { title: 'Hệ thống', paths: ['/users'] },
];

export default function Sidebar({ collapsed, onCollapse }) {
    const navigate = useNavigate();
    const location = useLocation();

    const visibleItems = MENU_ITEMS.filter((item) => hasRole(item.roles));

    const groupedItems = MENU_GROUPS.map((group) => {
        const children = visibleItems
            .filter((item) => group.paths.includes(item.path))
            .map((item) => ({
                key: item.path,
                icon: item.icon,
                label: item.label,
            }));

        if (children.length === 0) return null;

        if (collapsed) {
            return children;
        }

        return {
            type: 'group',
            label: group.title,
            children,
        };
    })
        .flat()
        .filter(Boolean);

    const selectedKey = MENU_ITEMS.find((item) => location.pathname.startsWith(item.path))?.path;

    return (
        <Sider
            className="bm-sider"
            collapsible
            collapsed={collapsed}
            onCollapse={onCollapse}
            breakpoint="lg"
            collapsedWidth={72}
            width={236}
            theme="dark"
        >
            <div className={`sidebar-logo ${collapsed ? 'sidebar-logo-collapsed' : ''}`}>
                <img
                    src="/favicon.svg"
                    alt="BlueMoon"
                    width={32}
                    height={32}
                    style={{ borderRadius: 8, flexShrink: 0 }}
                />
                {!collapsed && <span>BlueMoon</span>}
            </div>
            <Menu
                theme="dark"
                mode="inline"
                selectedKeys={selectedKey ? [selectedKey] : []}
                items={groupedItems}
                onClick={({ key }) => navigate(key)}
            />
        </Sider>
    );
}
