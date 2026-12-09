import {
    ApartmentOutlined,
    LockOutlined,
    MailOutlined,
    SettingOutlined,
    UserOutlined,
} from '@ant-design/icons';
import {
    Alert,
    Button,
    Card,
    Form,
    Input,
    Modal,
    Tabs,
    Tooltip,
    Typography,
    message,
} from 'antd';
import { useState } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { login } from '../api/authApi';
import { USE_MOCK, getErrorMessage } from '../api/axiosClient';
import { isAuthenticated } from '../utils/auth';

export default function LoginPage() {
    const navigate = useNavigate();
    const location = useLocation();
    const [activeTab, setActiveTab] = useState('login');
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState('');
    const [changePwdOpen, setChangePwdOpen] = useState(false);
    const [changePwdLoading, setChangePwdLoading] = useState(false);
    const [forgotOpen, setForgotOpen] = useState(false);

    const [loginForm] = Form.useForm();
    const [registerForm] = Form.useForm();
    const [forgotForm] = Form.useForm();
    const [changePwdForm] = Form.useForm();

    // Đã đăng nhập rồi thì không cần vào lại trang này
    if (isAuthenticated()) {
        return <Navigate to="/dashboard" replace />;
    }

    const handleTabChange = (key) => {
        setActiveTab(key);
        setError('');
    };

    const handleLogin = async ({ username, password }) => {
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

    const handleRegister = async (values) => {
        setLoading(true);
        setError('');
        try {
            // Mô phỏng đăng ký tài khoản khi chưa có endpoint đăng ký
            await new Promise((resolve) => setTimeout(resolve, 400));
            message.success(`Đăng ký tài khoản "${values.username.trim()}" thành công! Vui lòng đăng nhập.`);
            registerForm.resetFields();
            setActiveTab('login');
        } catch (err) {
            setError(getErrorMessage(err, 'Đăng ký thất bại'));
        } finally {
            setLoading(false);
        }
    };

    const handleForgotPassword = async (values) => {
        setLoading(true);
        setError('');
        try {
            await new Promise((resolve) => setTimeout(resolve, 400));
            message.success(`Đã đặt lại mật khẩu cho tài khoản "${values.username.trim()}". Vui lòng đăng nhập lại.`);
            forgotForm.resetFields();
            setForgotOpen(false);
        } catch (err) {
            setError(getErrorMessage(err, 'Không thể đặt lại mật khẩu'));
        } finally {
            setLoading(false);
        }
    };

    const handleChangePassword = async (values) => {
        setChangePwdLoading(true);
        try {
            await new Promise((resolve) => setTimeout(resolve, 400));
            message.success(`Đổi mật khẩu cho tài khoản "${values.username.trim()}" thành công!`);
            changePwdForm.resetFields();
            setChangePwdOpen(false);
        } catch (err) {
            message.error(getErrorMessage(err, 'Đổi mật khẩu thất bại'));
        } finally {
            setChangePwdLoading(false);
        }
    };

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
                            onClick={() => setForgotOpen(true)}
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
                        rules={[{ required: true, whitespace: true, message: 'Vui lòng nhập họ và tên' }]}
                    >
                        <Input prefix={<UserOutlined />} placeholder="Nguyễn Văn A" />
                    </Form.Item>
                    <Form.Item
                        name="username"
                        label="Tên đăng nhập"
                        rules={[
                            { required: true, whitespace: true, message: 'Vui lòng nhập tên đăng nhập' },
                            { min: 4, message: 'Tên đăng nhập tối thiểu 4 ký tự' },
                        ]}
                    >
                        <Input prefix={<UserOutlined />} placeholder="Nhập tên đăng nhập" />
                    </Form.Item>
                    <Form.Item
                        name="email"
                        label="Email"
                        rules={[
                            { required: true, message: 'Vui lòng nhập email' },
                            { type: 'email', message: 'Email không hợp lệ' },
                        ]}
                    >
                        <Input prefix={<MailOutlined />} placeholder="example@bluemoon.vn" />
                    </Form.Item>
                    <Form.Item
                        name="password"
                        label="Mật khẩu"
                        rules={[
                            { required: true, message: 'Vui lòng nhập mật khẩu' },
                            { min: 6, message: 'Mật khẩu tối thiểu 6 ký tự' },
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
                <Card style={{ width: 420, maxWidth: '100%', position: 'relative' }}>
                    <Tooltip title="Đổi mật khẩu">
                        <Button
                            type="text"
                            icon={<SettingOutlined />}
                            aria-label="Đổi mật khẩu"
                            onClick={() => setChangePwdOpen(true)}
                            style={{ position: 'absolute', top: 12, right: 12 }}
                        />
                    </Tooltip>

                    <Typography.Title level={3} style={{ textAlign: 'center', marginBottom: 4 }}>
                        BlueMoon
                    </Typography.Title>
                    <Typography.Paragraph type="secondary" style={{ textAlign: 'center', marginBottom: 16 }}>
                        Hệ thống quản lý thu phí chung cư
                    </Typography.Paragraph>

                    {error && <Alert type="error" message={error} showIcon style={{ marginBottom: 16 }} />}

                    <Tabs activeKey={activeTab} onChange={handleTabChange} centered items={tabItems} />

                    {USE_MOCK && (
                        <Typography.Paragraph type="secondary" style={{ marginTop: 16, marginBottom: 0, fontSize: 12 }}>
                            Có thể đăng nhập bằng admin, manager1 hoặc ketoan1, mật khẩu bất kỳ.
                        </Typography.Paragraph>
                    )}
                </Card>
            </div>

            <Modal
                title="Quên mật khẩu"
                open={forgotOpen}
                onCancel={() => {
                    setForgotOpen(false);
                    forgotForm.resetFields();
                }}
                footer={null}
                destroyOnClose
            >
                <Form
                    form={forgotForm}
                    layout="vertical"
                    onFinish={handleForgotPassword}
                    disabled={loading}
                >
                    <Form.Item
                        name="username"
                        label="Tên đăng nhập hoặc Email"
                        rules={[{ required: true, whitespace: true, message: 'Vui lòng nhập tên đăng nhập hoặc email' }]}
                    >
                        <Input prefix={<UserOutlined />} placeholder="Nhập tên đăng nhập / email" />
                    </Form.Item>
                    <Form.Item
                        name="newPassword"
                        label="Mật khẩu mới"
                        rules={[
                            { required: true, message: 'Vui lòng nhập mật khẩu mới' },
                            { min: 6, message: 'Mật khẩu tối thiểu 6 ký tự' },
                        ]}
                    >
                        <Input.Password prefix={<LockOutlined />} placeholder="Nhập mật khẩu mới" />
                    </Form.Item>
                    <Form.Item
                        name="confirmNewPassword"
                        label="Xác nhận mật khẩu mới"
                        dependencies={['newPassword']}
                        rules={[
                            { required: true, message: 'Vui lòng xác nhận mật khẩu mới' },
                            ({ getFieldValue }) => ({
                                validator(_, value) {
                                    if (!value || getFieldValue('newPassword') === value) {
                                        return Promise.resolve();
                                    }
                                    return Promise.reject(new Error('Mật khẩu xác nhận không khớp'));
                                },
                            }),
                        ]}
                    >
                        <Input.Password prefix={<LockOutlined />} placeholder="Nhập lại mật khẩu mới" />
                    </Form.Item>
                    <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
                        <Button
                            onClick={() => {
                                setForgotOpen(false);
                                forgotForm.resetFields();
                            }}
                        >
                            Hủy
                        </Button>
                        <Button type="primary" htmlType="submit" loading={loading}>
                            Đặt lại mật khẩu
                        </Button>
                    </div>
                </Form>
            </Modal>

            <Modal
                title="Đổi mật khẩu"
                open={changePwdOpen}
                onCancel={() => {
                    setChangePwdOpen(false);
                    changePwdForm.resetFields();
                }}
                footer={null}
                destroyOnClose
            >
                <Form
                    form={changePwdForm}
                    layout="vertical"
                    onFinish={handleChangePassword}
                    disabled={changePwdLoading}
                >
                    <Form.Item
                        name="username"
                        label="Tên đăng nhập"
                        rules={[{ required: true, whitespace: true, message: 'Vui lòng nhập tên đăng nhập' }]}
                    >
                        <Input prefix={<UserOutlined />} placeholder="Nhập tên đăng nhập" />
                    </Form.Item>
                    <Form.Item
                        name="currentPassword"
                        label="Mật khẩu hiện tại"
                        rules={[{ required: true, message: 'Vui lòng nhập mật khẩu hiện tại' }]}
                    >
                        <Input.Password prefix={<LockOutlined />} placeholder="Nhập mật khẩu hiện tại" />
                    </Form.Item>
                    <Form.Item
                        name="newPassword"
                        label="Mật khẩu mới"
                        rules={[
                            { required: true, message: 'Vui lòng nhập mật khẩu mới' },
                            { min: 6, message: 'Mật khẩu tối thiểu 6 ký tự' },
                        ]}
                    >
                        <Input.Password prefix={<LockOutlined />} placeholder="Tối thiểu 6 ký tự" />
                    </Form.Item>
                    <Form.Item
                        name="confirmNewPassword"
                        label="Xác nhận mật khẩu mới"
                        dependencies={['newPassword']}
                        rules={[
                            { required: true, message: 'Vui lòng xác nhận mật khẩu mới' },
                            ({ getFieldValue }) => ({
                                validator(_, value) {
                                    if (!value || getFieldValue('newPassword') === value) {
                                        return Promise.resolve();
                                    }
                                    return Promise.reject(new Error('Mật khẩu xác nhận không khớp'));
                                },
                            }),
                        ]}
                    >
                        <Input.Password prefix={<LockOutlined />} placeholder="Nhập lại mật khẩu mới" />
                    </Form.Item>
                    <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
                        <Button
                            onClick={() => {
                                setChangePwdOpen(false);
                                changePwdForm.resetFields();
                            }}
                        >
                            Hủy
                        </Button>
                        <Button type="primary" htmlType="submit" loading={changePwdLoading}>
                            Xác nhận đổi mật khẩu
                        </Button>
                    </div>
                </Form>
            </Modal>
        </div>
    );
}
