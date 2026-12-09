import { Layout } from 'antd';
import { useState } from 'react';
import { Outlet } from 'react-router-dom';
import AppFooter from './AppFooter';
import AppHeader from './AppHeader';
import Sidebar from './Sidebar';

const { Content } = Layout;

/** Khung chung của các trang quản trị: menu trái + header + nội dung trang (Outlet) + footer. */
export default function MainLayout() {
    const [collapsed, setCollapsed] = useState(false);

    return (
        <Layout style={{ minHeight: '100vh' }}>
            <Sidebar collapsed={collapsed} onCollapse={setCollapsed} />
            <Layout className="app-main-layout">
                <AppHeader />
                <Content className="app-content">
                    <Outlet />
                </Content>
                <AppFooter />
            </Layout>
        </Layout>
    );
}
