import { Layout } from 'antd';
import { useState } from 'react';
import { Outlet } from 'react-router-dom';
import AppHeader from './AppHeader';
import Sidebar from './Sidebar';

const { Content } = Layout;

/** Khung chung của các trang quản trị: menu trái + header + nội dung trang (Outlet). */
export default function MainLayout() {
    const [collapsed, setCollapsed] = useState(false);

    return (
        <Layout style={{ minHeight: '100vh' }}>
            <Sidebar collapsed={collapsed} onCollapse={setCollapsed} />
            <Layout>
                <AppHeader />
                <Content className="app-content">
                    <Outlet />
                </Content>
            </Layout>
        </Layout>
    );
}
