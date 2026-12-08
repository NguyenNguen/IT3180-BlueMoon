import { LockOutlined, UserOutlined } from '@ant-design/icons';
import { Alert, Button, Card, Form, Input, Typography } from 'antd';
import { useState } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { login } from '../api/authApi';
import { USE_MOCK, getErrorMessage } from '../api/axiosClient';
import { isAuthenticated } from '../utils/auth';

export default function LoginPage() {
    const navigate = useNavigate();
    const location = useLocation();
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState('');

    // Đã đăng nhập rồi thì không cần vào lại trang này
    if (isAuthenticated()) {
        return <Navigate to="/dashboard" replace />;
    }

    const handleSubmit = async ({ username, password }) => {
        setLoading(true);
        setError('');
        try {
            await login(username.trim(), password);
            // Quay lại trang người dùng định vào trước khi bị chuyển sang /login
            navigate(location.state?.from || '/dashboard', { replace: true });
        } catch (err) {
            setError(getErrorMessage(err, 'Đăng nhập thất bại'));
            setLoading(false);
        }
    };

    return (
        <div className="login-page">
            <Card style={{ width: 380 }}>
                <Typography.Title level={3} style={{ textAlign: 'center', marginBottom: 4 }}>
                    BlueMoon
                </Typography.Title>
                <Typography.Paragraph type="secondary" style={{ textAlign: 'center' }}>
                    Đăng nhập Ban quản trị chung cư
                </Typography.Paragraph>

                {error && <Alert type="error" title={error} showIcon style={{ marginBottom: 16 }} />}

                <Form layout="vertical" onFinish={handleSubmit} disabled={loading}>
                    <Form.Item
                        name="username"
                        label="Tên đăng nhập"
                        rules={[{ required: true, whitespace: true, message: 'Vui lòng nhập tên đăng nhập' }]}
                    >
                        <Input prefix={<UserOutlined />} autoFocus />
                    </Form.Item>
                    <Form.Item
                        name="password"
                        label="Mật khẩu"
                        rules={[{ required: true, message: 'Vui lòng nhập mật khẩu' }]}
                    >
                        <Input.Password prefix={<LockOutlined />} />
                    </Form.Item>
                    <Button type="primary" htmlType="submit" block loading={loading}>
                        Đăng nhập
                    </Button>
                </Form>

                {USE_MOCK && (
                    <Typography.Paragraph type="secondary" style={{ marginTop: 16, marginBottom: 0, fontSize: 12 }}>
                        Đang dùng dữ liệu giả: đăng nhập bằng admin, manager1 hoặc ketoan1, mật khẩu bất kỳ.
                    </Typography.Paragraph>
                )}
            </Card>
        </div>
    );
}
