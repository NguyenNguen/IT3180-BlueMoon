import { Col, Layout, Modal, Row, Space, Typography } from 'antd';

const { Footer } = Layout;

export default function AppFooter() {
    const showGuide = (e) => {
        e.preventDefault();
        Modal.info({
            title: 'Hướng dẫn sử dụng nhanh',
            content: (
                <div>
                    <p>1. Vào mục <strong>Căn hộ / Nhân khẩu</strong> để cập nhật thông tin cư dân.</p>
                    <p>2. Vào mục <strong>Khoản thu / Đợt thu</strong> để tạo kỳ thu phí hàng tháng.</p>
                    <p>3. Vào mục <strong>Thu phí</strong> để ghi nhận thanh toán và in phiếu thu.</p>
                </div>
            ),
            okText: 'Đã hiểu',
        });
    };

    return (
        <Footer className="app-footer">
            <Row justify="space-between" align="middle" gutter={[16, 8]}>
                <Col xs={24} md={12} style={{ textAlign: 'left' }}>
                    <Typography.Text style={{ display: 'block', fontWeight: 500, color: 'var(--bm-text-primary)' }}>
                        © 2026 Ban quản trị Chung cư BlueMoon. Bảo lưu mọi quyền.
                    </Typography.Text>
                    <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                        Hệ thống quản lý thu phí chung cư · Phiên bản v1.0
                    </Typography.Text>
                </Col>
                <Col xs={24} md={12} style={{ textAlign: 'right' }}>
                    <Space split={<span style={{ color: 'var(--bm-border)' }}>|</span>} wrap>
                        <Typography.Text type="secondary" style={{ fontSize: 13 }}>
                            Liên hệ BQT: <strong>bqt@bluemoon.vn</strong> · Hotline: <strong>1900 6868</strong>
                        </Typography.Text>
                        <Typography.Link href="#guide" onClick={showGuide} style={{ fontSize: 13 }}>
                            Hướng dẫn sử dụng
                        </Typography.Link>
                    </Space>
                </Col>
            </Row>
        </Footer>
    );
}
