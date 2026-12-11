import { ApartmentOutlined, LockOutlined, UserOutlined } from '@ant-design/icons';
import { Alert, App, Button, Card, Form, Input, Tabs, Typography } from 'antd';
import { useState } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { login, register } from '../api/authApi';
import { USE_MOCK, getErrorMessage, getFieldErrors } from '../api/axiosClient';
import { isAuthenticated } from '../utils/auth';
import { passwordMaxBytesRule } from '../utils/form';

export default function LoginPage() {
    const navigate = useNavigate();
    const location = useLocation();
    const { message } = App.useApp();
    const [activeTab, setActiveTab] = useState('login');
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState('');
    const [notice, setNotice] = useState('');

    const [loginForm] = Form.useForm();
    const [registerForm] = Form.useForm();

    // Đã đăng nhập rồi thì không cần vào lại trang này
    if (isAuthenticated()) {
        return <Navigate to="/dashboard" replace />;
    }

    const handleTabChange = (key) => {
        setActiveTab(key);
        setError('');
        setNotice('');
    };

    const handleLogin = async ({ username, password }) => {
        setLoading(true);
        setError('');
        setNotice('');
        try {
            await login(username.trim(), password);
            // Quay lại trang người dùng định vào trước khi bị chuyển sang /login
            navigate(location.state?.from || '/dashboard', { replace: true });
        } catch (err) {
            setError(getErrorMessage(err, 'Đăng nhập thất bại'));
            setLoading(false);
        }
    };

    /** POST /auth/register: tài khoản mới chờ ADMIN duyệt, chưa đăng nhập được ngay. */
    const handleRegister = async ({ username, fullName, password }) => {
        setLoading(true);
        setError('');
        try {
            const result = await register({ username: username.trim(), fullName: fullName.trim(), password });
            registerForm.resetFields();
            loginForm.setFieldsValue({ username: result.username, password: undefined });
            setActiveTab('login');
            setNotice(
                `Đã gửi đăng ký tài khoản "${result.username}". Bạn đăng nhập được sau khi quản trị viên duyệt và gán vai trò.`
            );
        } catch (err) {
            const fieldErrors = getFieldErrors(err);
            if (fieldErrors.length) registerForm.setFields(fieldErrors);
            setError(getErrorMessage(err, 'Đăng ký thất bại'));
        } finally {
            setLoading(false);
        }
    };

    // Backend chưa có API quên mật khẩu: quản trị viên hỗ trợ trực tiếp.
    const handleForgotPassword = () =>
        message.info('Vui lòng liên hệ quản trị viên chung cư để được hỗ trợ đặt lại mật khẩu.');

    const tabItems = [
        {
            key: 'login',
            label: 'Đăng nhập',
            children: (
                <Form form={loginForm} layout="vertical" onFinish={handleLogin} disabled={loading}>
                    <Form.Item
                        name="username"
                        label="Tên đăng nhập"
                        rules={[{ required: true, whitespace: true, message: 'Vui lòng nhập tên đăng nhập' }]}
                    >
                        <Input prefix={<UserOutlined />} placeholder="Nhập tên đăng nhập" autoFocus />
                    </Form.Item>
                    <Form.Item
                        name="password"
                        label="Mật khẩu"
                        rules={[{ required: true, message: 'Vui lòng nhập mật khẩu' }]}
                    >
                        <Input.Password prefix={<LockOutlined />} placeholder="Nhập mật khẩu" />
                    </Form.Item>
                    <div style={{ display: 'flex', justifyContent: 'flex-end', marginBottom: 16 }}>
                        <Button
                            type="link"
                            size="small"
                            style={{ padding: 0 }}
                            onClick={handleForgotPassword}
                        >
                            Quên mật khẩu?
                        </Button>
                    </div>
                    <Button type="primary" htmlType="submit" block loading={loading}>
                        Đăng nhập
                    </Button>
                </Form>
            ),
        },
        {
            key: 'register',
            label: 'Đăng ký',
            children: (
                <Form form={registerForm} layout="vertical" onFinish={handleRegister} disabled={loading}>
                    <Form.Item
                        name="fullName"
                        label="Họ và tên"
                        rules={[
                            { required: true, whitespace: true, message: 'Vui lòng nhập họ và tên' },
                            { max: 100, message: 'Tối đa 100 ký tự' },
                        ]}
                    >
                        <Input prefix={<UserOutlined />} placeholder="Nguyễn Văn A" />
                    </Form.Item>
                    <Form.Item
                        name="username"
                        label="Tên đăng nhập"
                        rules={[
                            { required: true, whitespace: true, message: 'Vui lòng nhập tên đăng nhập' },
                            { min: 4, message: 'Tên đăng nhập tối thiểu 4 ký tự' },
                            { max: 50, message: 'Tối đa 50 ký tự' },
                        ]}
                    >
                        <Input prefix={<UserOutlined />} placeholder="Nhập tên đăng nhập" autoComplete="username" />
                    </Form.Item>
                    <Form.Item
                        name="password"
                        label="Mật khẩu"
                        rules={[
                            { required: true, message: 'Vui lòng nhập mật khẩu' },
                            { min: 6, message: 'Mật khẩu tối thiểu 6 ký tự' },
                            passwordMaxBytesRule,
                        ]}
                    >
                        <Input.Password prefix={<LockOutlined />} placeholder="Tối thiểu 6 ký tự" />
                    </Form.Item>
                    <Form.Item
                        name="confirmPassword"
                        label="Xác nhận mật khẩu"
                        dependencies={['password']}
                        rules={[
                            { required: true, message: 'Vui lòng xác nhận mật khẩu' },
                            ({ getFieldValue }) => ({
                                validator(_, value) {
                                    if (!value || getFieldValue('password') === value) {
                                        return Promise.resolve();
                                    }
                                    return Promise.reject(new Error('Mật khẩu xác nhận không khớp'));
                                },
                            }),
                        ]}
                    >
                        <Input.Password prefix={<LockOutlined />} placeholder="Nhập lại mật khẩu" />
                    </Form.Item>
                    <Button type="primary" htmlType="submit" block loading={loading}>
                        Đăng ký tài khoản
                    </Button>
                </Form>
            ),
        },
    ];

    return (
        <div className="login-page">
            <div className="login-hero">
                <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
                    <span
                        style={{
                            width: 40,
                            height: 40,
                            borderRadius: 10,
                            background: 'rgba(255,255,255,0.18)',
                            display: 'inline-flex',
                            alignItems: 'center',
                            justifyContent: 'center',
                        }}
                    >
                        <ApartmentOutlined style={{ fontSize: 22, color: '#fff' }} />
                    </span>
                    <Typography.Title level={4} style={{ color: '#fff', margin: 0 }}>
                        BlueMoon
                    </Typography.Title>
                </div>

                <div>
                    <Typography.Title level={2} style={{ color: '#fff', marginBottom: 12 }}>
                        Quản lý chung cư thông minh, minh bạch &amp; hiệu quả
                    </Typography.Title>
                    <Typography.Paragraph style={{ color: 'rgba(255,255,255,0.82)', fontSize: 15 }}>
                        Theo dõi căn hộ, nhân khẩu, đợt thu phí và công nợ tập trung trên một nền tảng duy nhất.
                    </Typography.Paragraph>
                </div>

                <Typography.Text style={{ color: 'rgba(255,255,255,0.65)', fontSize: 13 }}>
                    © 2026 Ban quản trị Chung cư BlueMoon
                </Typography.Text>
            </div>

            <div className="login-form-side">
                <Card style={{ width: 420, maxWidth: '100%' }}>
                    <Typography.Title level={3} style={{ textAlign: 'center', marginBottom: 4 }}>
                        BlueMoon
                    </Typography.Title>
                    <Typography.Paragraph type="secondary" style={{ textAlign: 'center', marginBottom: 16 }}>
                        Hệ thống quản lý thu phí chung cư
                    </Typography.Paragraph>

                    {error && <Alert type="error" message={error} showIcon style={{ marginBottom: 16 }} />}
                    {notice && <Alert type="success" message={notice} showIcon style={{ marginBottom: 16 }} />}

                    <Tabs activeKey={activeTab} onChange={handleTabChange} centered items={tabItems} />

                    {USE_MOCK && (
                        <Typography.Paragraph type="secondary" style={{ marginTop: 16, marginBottom: 0, fontSize: 12 }}>
                            Có thể đăng nhập bằng admin, manager1 hoặc ketoan1, mật khẩu bất kỳ.
                        </Typography.Paragraph>
                    )}
                </Card>
            </div>
        </div>
    );
}
