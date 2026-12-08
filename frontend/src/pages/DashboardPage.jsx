import { Card, Typography } from 'antd';
import PageHeader from '../components/PageHeader';
import { getCurrentUser } from '../utils/auth';

/**
 * Trang mặc định sau khi đăng nhập.
 * Số liệu thống kê sẽ lấy từ GET /api/statistics/dashboard (chức năng Thống kê làm sau).
 */
export default function DashboardPage() {
    const user = getCurrentUser();
    return (
        <>
            <PageHeader title="Tổng quan" />
            <Card>
                <Typography.Paragraph>Xin chào {user?.fullName}.</Typography.Paragraph>
                <Typography.Paragraph type="secondary" style={{ marginBottom: 0 }}>
                    Thống kê căn hộ, nhân khẩu và tình hình thu phí sẽ hiển thị ở đây.
                </Typography.Paragraph>
            </Card>
        </>
    );
}
