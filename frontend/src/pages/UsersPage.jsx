import {
    KeyOutlined,
    LockOutlined,
    PlusOutlined,
    UnlockOutlined,
    UserOutlined,
} from '@ant-design/icons';
import {
    Button,
    Card,
    Col,
    Form,
    Input,
    Modal,
    Popconfirm,
    Row,
    Select,
    Space,
    Table,
    Tabs,
    Tag,
    Typography,
    message,
} from 'antd';
import { useEffect, useState } from 'react';
import PageHeader from '../components/PageHeader';
import accountAdminApi from '../api/accountAdminApi';
import profileApi from '../api/profileApi';
import { getErrorMessage } from '../api/client';
import { getCurrentUser, hasRole, saveUser } from '../utils/auth';

const ROLE_OPTIONS = [
    { value: 'ADMIN', label: 'Quản trị viên', color: 'red' },
    { value: 'MANAGER', label: 'Ban quản lý', color: 'blue' },
    { value: 'ACCOUNTANT', label: 'Kế toán', color: 'green' },
];

export default function UsersPage() {
    const currentUser = getCurrentUser();
    const isAdmin = hasRole(['ADMIN']);

    const [accounts, setAccounts] = useState([]);
    const [loading, setLoading] = useState(false);
    const [createOpen, setCreateOpen] = useState(false);

    useEffect(() => {
        if (!isAdmin) return;
        setLoading(true);
        accountAdminApi
            .getPendingUsers()
            .then((data) => setAccounts(Array.isArray(data) ? data : data?.content || []))
            .catch((err) => message.error(getErrorMessage(err)))
            .finally(() => setLoading(false));
    }, [isAdmin]);

    const [profileForm] = Form.useForm();
    const [passwordForm] = Form.useForm();
    const [createForm] = Form.useForm();

    const handleUpdateProfile = async (values) => {
        try {
            const updated = await profileApi.updateMe(values);
            saveUser(updated);
            message.success(`Đã cập nhật hồ sơ cho ${values.fullName}`);
        } catch (err) {
            message.error(getErrorMessage(err));
        }
    };

    const handleChangePassword = async (values) => {
        try {
            await profileApi.changePassword(values);
            message.success('Đã đổi mật khẩu thành công');
            passwordForm.resetFields();
        } catch (err) {
            message.error(getErrorMessage(err));
        }
    };

    const handleCreateAccount = (values) => {
        const newAcc = {
            id: String(Date.now()),
            username: values.username.trim(),
            fullName: values.fullName.trim(),
            email: values.email.trim(),
            role: values.role,
            active: true,
        };
        setAccounts((prev) => [newAcc, ...prev]);
        message.success(`Đã tạo tài khoản "${newAcc.username}"`);
        createForm.resetFields();
        setCreateOpen(false);
    };

    const handleToggleLock = async (record) => {
        try {
            await accountAdminApi.lockUser(record.id, { locked: record.active });
            setAccounts((prev) =>
                prev.map((a) => (a.id === record.id ? { ...a, active: !a.active } : a))
            );
            message.success(
                record.active
                    ? `Đã khóa tài khoản "${record.username}"`
                    : `Đã mở khóa tài khoản "${record.username}"`
            );
        } catch (err) {
            message.error(getErrorMessage(err));
        }
    };

    const handleResetPassword = (record) => {
        message.success(`Đã đặt lại mật khẩu mặc định cho "${record.username}"`);
    };

    const handleChangeRole = (id, role) => {
        setAccounts((prev) => prev.map((a) => (a.id === id ? { ...a, role } : a)));
        message.success('Đã cập nhật phân quyền');
    };

    const accountColumns = [
        {
            title: 'Tên đăng nhập',
            dataIndex: 'username',
            key: 'username',
            render: (text) => <Typography.Text strong>{text}</Typography.Text>,
        },
        { title: 'Họ và tên', dataIndex: 'fullName', key: 'fullName' },
        { title: 'Email', dataIndex: 'email', key: 'email' },
        {
            title: 'Vai trò',
            dataIndex: 'role',
            key: 'role',
            render: (role, record) => (
                <Select
                    size="small"
                    value={role}
                    onChange={(val) => handleChangeRole(record.id, val)}
                    options={ROLE_OPTIONS}
                    style={{ width: 140 }}
                />
            ),
        },
        {
            title: 'Trạng thái',
            dataIndex: 'active',
            key: 'active',
            render: (active) => (
                <Tag color={active ? 'green' : 'red'}>{active ? 'Hoạt động' : 'Đã khóa'}</Tag>
            ),
        },
        {
            title: 'Thao tác',
            key: 'actions',
            width: 150,
            render: (_, record) => (
                <Space size="small">
                    <Popconfirm
                        title={`Đặt lại mật khẩu cho "${record.username}"?`}
                        onConfirm={() => handleResetPassword(record)}
                        okText="Đặt lại"
                        cancelText="Hủy"
                    >
                        <Button type="text" icon={<KeyOutlined />} title="Đặt lại mật khẩu" />
                    </Popconfirm>
                    <Popconfirm
                        title={
                            record.active
                                ? `Khóa tài khoản "${record.username}"?`
                                : `Mở khóa tài khoản "${record.username}"?`
                        }
                        onConfirm={() => handleToggleLock(record)}
                        okText="Xác nhận"
                        cancelText="Hủy"
                    >
                        <Button
                            type="text"
                            danger={record.active}
                            icon={record.active ? <LockOutlined /> : <UnlockOutlined />}
                            title={record.active ? 'Khóa tài khoản' : 'Mở khóa'}
                        />
                    </Popconfirm>
                </Space>
            ),
        },
    ];

    const profileTab = (
        <Row gutter={16}>
            <Col xs={24} lg={12}>
                <Card title="Thông tin cá nhân" size="small">
                    <Form
                        form={profileForm}
                        layout="vertical"
                        initialValues={{
                            username: currentUser?.username || '',
                            fullName: currentUser?.fullName || '',
                            email: currentUser?.email || '',
                        }}
                        onFinish={handleUpdateProfile}
                    >
                        <Form.Item name="username" label="Tên đăng nhập">
                            <Input prefix={<UserOutlined />} disabled />
                        </Form.Item>
                        <Form.Item
                            name="fullName"
                            label="Họ và tên"
                            rules={[{ required: true, whitespace: true, message: 'Vui lòng nhập họ tên' }]}
                        >
                            <Input />
                        </Form.Item>
                        <Form.Item
                            name="email"
                            label="Email"
                            rules={[{ type: 'email', message: 'Email không hợp lệ' }]}
                        >
                            <Input />
                        </Form.Item>
                        <Button type="primary" htmlType="submit">
                            Lưu thông tin
                        </Button>
                    </Form>
                </Card>
            </Col>

            <Col xs={24} lg={12}>
                <Card title="Đổi mật khẩu" size="small">
                    <Form form={passwordForm} layout="vertical" onFinish={handleChangePassword}>
                        <Form.Item
                            name="currentPassword"
                            label="Mật khẩu hiện tại"
                            rules={[{ required: true, message: 'Nhập mật khẩu hiện tại' }]}
                        >
                            <Input.Password prefix={<LockOutlined />} />
                        </Form.Item>
                        <Form.Item
                            name="newPassword"
                            label="Mật khẩu mới"
                            rules={[
                                { required: true, message: 'Nhập mật khẩu mới' },
                                { min: 6, message: 'Tối thiểu 6 ký tự' },
                            ]}
                        >
                            <Input.Password prefix={<LockOutlined />} />
                        </Form.Item>
                        <Form.Item
                            name="confirmPassword"
                            label="Xác nhận mật khẩu mới"
                            dependencies={['newPassword']}
                            rules={[
                                { required: true, message: 'Xác nhận mật khẩu mới' },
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
                            <Input.Password prefix={<LockOutlined />} />
                        </Form.Item>
                        <Button type="primary" htmlType="submit">
                            Đổi mật khẩu
                        </Button>
                    </Form>
                </Card>
            </Col>
        </Row>
    );

    const tabItems = [
        {
            key: 'profile',
            label: 'Hồ sơ cá nhân',
            children: profileTab,
        },
        ...(isAdmin
            ? [
                  {
                      key: 'manage',
                      label: `Quản lý tài khoản (${accounts.length})`,
                      children: (
                          <>
                              <div style={{ display: 'flex', justifyContent: 'flex-end', marginBottom: 16 }}>
                                  <Button
                                      type="primary"
                                      icon={<PlusOutlined />}
                                      onClick={() => setCreateOpen(true)}
                                  >
                                      Tạo tài khoản
                                  </Button>
                              </div>
                              <Table
                                  rowKey="id"
                                  dataSource={accounts}
                                  columns={accountColumns}
                                  pagination={{ pageSize: 8 }}
                              />
                          </>
                      ),
                  },
              ]
            : []),
    ];

    return (
        <>
            <PageHeader title="Tài khoản & Phân quyền" />

            <Card>
                <Tabs items={tabItems} />
            </Card>

            <Modal
                title="Tạo tài khoản mới"
                open={createOpen}
                onCancel={() => setCreateOpen(false)}
                footer={null}
                destroyOnClose
            >
                <Form
                    form={createForm}
                    layout="vertical"
                    initialValues={{ role: 'ACCOUNTANT' }}
                    onFinish={handleCreateAccount}
                >
                    <Form.Item
                        name="username"
                        label="Tên đăng nhập"
                        rules={[{ required: true, whitespace: true, message: 'Nhập tên đăng nhập' }]}
                    >
                        <Input prefix={<UserOutlined />} placeholder="VD: ketoan2" />
                    </Form.Item>
                    <Form.Item
                        name="fullName"
                        label="Họ và tên"
                        rules={[{ required: true, whitespace: true, message: 'Nhập họ tên' }]}
                    >
                        <Input placeholder="Nguyễn Văn B" />
                    </Form.Item>
                    <Form.Item
                        name="email"
                        label="Email"
                        rules={[
                            { required: true, message: 'Nhập email' },
                            { type: 'email', message: 'Email không hợp lệ' },
                        ]}
                    >
                        <Input placeholder="example@bluemoon.vn" />
                    </Form.Item>
                    <Form.Item name="role" label="Vai trò">
                        <Select options={ROLE_OPTIONS} />
                    </Form.Item>
                    <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
                        <Button onClick={() => setCreateOpen(false)}>Hủy</Button>
                        <Button type="primary" htmlType="submit">
                            Tạo tài khoản
                        </Button>
                    </div>
                </Form>
            </Modal>
        </>
    );
}
