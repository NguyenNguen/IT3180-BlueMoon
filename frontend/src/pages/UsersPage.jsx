import {
    CheckOutlined,
    EditOutlined,
    KeyOutlined,
    LockOutlined,
    ReloadOutlined,
    SearchOutlined,
    UnlockOutlined,
} from '@ant-design/icons';
import { App, Button, Card, Descriptions, Empty, Input, Popconfirm, Space, Table, Tabs, Tag, Typography } from 'antd';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { getErrorMessage } from '../api/axiosClient';
import { fetchAllPages } from '../api/fetchAllPages';
import {
    approveAccount,
    changePassword,
    getAccounts,
    getPendingAccounts,
    getProfile,
    lockAccount,
    unlockAccount,
    updateProfile,
} from '../api/authApi';
import ApproveAccountModal from '../components/ApproveAccountModal';
import ChangePasswordModal from '../components/ChangePasswordModal';
import EnumTag from '../components/EnumTag';
import PageHeader from '../components/PageHeader';
import ProfileFormModal from '../components/ProfileFormModal';
import { getCurrentUser, hasRole } from '../utils/auth';
import { ROLE } from '../utils/enums';
import { byBoolean, byEnumLabel, byText, matchesSearch } from '../utils/table';

const PAGE_SIZE = 10;

/** Ô tìm kiếm dùng chung cho hai bảng tài khoản: lọc ngay khi gõ, không cần dấu. */
function AccountSearch({ value, onChange, placeholder = 'Tìm tên đăng nhập, họ tên...' }) {
    return (
        <Input
            placeholder={placeholder}
            prefix={<SearchOutlined />}
            allowClear
            value={value}
            onChange={(e) => onChange(e.target.value)}
            style={{ width: 320, marginBottom: 16 }}
        />
    );
}

/** Hồ sơ người đăng nhập: GET / PATCH /auth/me và đổi mật khẩu. */
function ProfileTab() {
    const { message } = App.useApp();
    const [profile, setProfile] = useState(getCurrentUser());
    const [loading, setLoading] = useState(false);
    const [modal, setModal] = useState(null); // 'profile' | 'password' | null

    useEffect(() => {
        setLoading(true);
        getProfile()
            .then((data) => setProfile((prev) => ({ ...prev, ...data })))
            .catch((error) => message.error(getErrorMessage(error, 'Không tải được hồ sơ')))
            .finally(() => setLoading(false));
    }, [message]);

    const handleUpdateProfile = async (data) => {
        const saved = await updateProfile(data);
        setProfile((prev) => ({ ...prev, ...saved }));
        message.success('Đã cập nhật thông tin cá nhân');
        setModal(null);
    };

    const handleChangePassword = async (data) => {
        await changePassword(data);
        message.success('Đã đổi mật khẩu');
        setModal(null);
    };

    const roleLabel = ROLE[profile?.role]?.label;

    return (
        <>
            <Descriptions
                bordered
                column={1}
                size="middle"
                style={{ maxWidth: 640, marginBottom: 16 }}
                styles={{ label: { width: 180 } }}
                items={[
                    { key: 'username', label: 'Tên đăng nhập', children: <Typography.Text strong>{profile?.username}</Typography.Text> },
                    { key: 'fullName', label: 'Họ và tên', children: profile?.fullName },
                    { key: 'email', label: 'Email', children: profile?.email || '—' },
                    { key: 'phone', label: 'Số điện thoại', children: profile?.phone || '—' },
                    ...(roleLabel ? [{ key: 'role', label: 'Vai trò', children: roleLabel }] : []),
                ]}
            />
            <Space>
                <Button type="primary" icon={<EditOutlined />} loading={loading} onClick={() => setModal('profile')}>
                    Sửa thông tin
                </Button>
                <Button icon={<KeyOutlined />} onClick={() => setModal('password')}>
                    Đổi mật khẩu
                </Button>
            </Space>

            <ProfileFormModal
                open={modal === 'profile'}
                profile={profile}
                onCancel={() => setModal(null)}
                onSubmit={handleUpdateProfile}
            />
            <ChangePasswordModal open={modal === 'password'} onCancel={() => setModal(null)} onSubmit={handleChangePassword} />
        </>
    );
}

/**
 * Hàng chờ duyệt (ADMIN): GET /admin/users/pending, duyệt bằng POST /admin/users/{id}/approval.
 * onForbidden: gọi khi backend trả 403 (người dùng không phải ADMIN) để trang cha ẩn tab.
 */
function PendingAccountsTab({ onForbidden, onCountChange, onApproved }) {
    const { message } = App.useApp();
    const [accounts, setAccounts] = useState([]);
    const [search, setSearch] = useState('');
    const [loading, setLoading] = useState(false);
    const [approving, setApproving] = useState(null);

    const load = useCallback(async () => {
        setLoading(true);
        try {
            const list = await fetchAllPages(getPendingAccounts);
            setAccounts(list);
            onCountChange(list.length);
        } catch (error) {
            if (error?.response?.status === 403) onForbidden();
            else message.error(getErrorMessage(error, 'Không tải được danh sách chờ duyệt'));
        } finally {
            setLoading(false);
        }
    }, [message, onForbidden, onCountChange]);

    const filtered = useMemo(
        () => accounts.filter((a) => matchesSearch(search, a.username, a.fullName)),
        [accounts, search]
    );

    useEffect(() => {
        load();
    }, [load]);

    const handleApprove = async ({ role }) => {
        await approveAccount(approving.id, role);
        message.success(`Đã duyệt "${approving.username}" với vai trò ${ROLE[role].label}`);
        setApproving(null);
        load();
        onApproved();
    };

    const columns = [
        {
            title: 'Tên đăng nhập',
            dataIndex: 'username',
            sorter: byText('username'),
            render: (text) => <Typography.Text strong>{text}</Typography.Text>,
        },
        { title: 'Họ và tên', dataIndex: 'fullName', sorter: byText('fullName') },
        {
            title: 'Thao tác',
            key: 'actions',
            width: 120,
            render: (_, record) => (
                <Button type="primary" size="small" icon={<CheckOutlined />} onClick={() => setApproving(record)}>
                    Duyệt
                </Button>
            ),
        },
    ];

    return (
        <>
            <Space style={{ marginBottom: 16, width: '100%', justifyContent: 'space-between' }}>
                <Typography.Text type="secondary">
                    Tài khoản tự đăng ký chưa đăng nhập được cho tới khi được duyệt và gán vai trò.
                </Typography.Text>
                <Button icon={<ReloadOutlined />} onClick={load} loading={loading}>
                    Làm mới
                </Button>
            </Space>
            <AccountSearch value={search} onChange={setSearch} />
            <Table
                rowKey="id"
                loading={loading}
                dataSource={filtered}
                columns={columns}
                locale={{
                    emptyText: (
                        <Empty description={search ? 'Không có tài khoản phù hợp' : 'Không có tài khoản nào chờ duyệt'} />
                    ),
                }}
                pagination={{ pageSize: PAGE_SIZE, hideOnSinglePage: true }}
            />
            <ApproveAccountModal
                open={Boolean(approving)}
                account={approving}
                onCancel={() => setApproving(null)}
                onSubmit={handleApprove}
            />
        </>
    );
}

/**
 * Danh sách tài khoản đã duyệt (ADMIN): GET /admin/users, khóa / mở khóa bằng POST /admin/users/{id}/lock|unlock.
 * reloadKey: tăng lên khi vừa duyệt tài khoản ở tab Chờ duyệt để tải lại danh sách.
 */
function AccountsTab({ onForbidden, reloadKey }) {
    const { message } = App.useApp();
    const [accounts, setAccounts] = useState([]);
    const [search, setSearch] = useState('');
    const [loading, setLoading] = useState(false);
    const [busyId, setBusyId] = useState(null);
    const currentUsername = getCurrentUser()?.username;

    const load = useCallback(async () => {
        setLoading(true);
        try {
            setAccounts(await fetchAllPages(getAccounts));
        } catch (error) {
            if (error?.response?.status === 403) onForbidden();
            else message.error(getErrorMessage(error, 'Không tải được danh sách tài khoản'));
        } finally {
            setLoading(false);
        }
    }, [message, onForbidden]);

    const filtered = useMemo(
        () => accounts.filter((a) => matchesSearch(search, a.username, a.fullName, a.email, ROLE[a.role]?.label)),
        [accounts, search]
    );

    useEffect(() => {
        load();
    }, [load, reloadKey]);

    const toggleLock = async (account) => {
        setBusyId(account.id);
        try {
            if (account.active) {
                await lockAccount(account.id);
                message.success(`Đã khóa tài khoản "${account.username}"`);
            } else {
                await unlockAccount(account.id);
                message.success(`Đã mở khóa tài khoản "${account.username}"`);
            }
            load();
        } catch (error) {
            message.error(getErrorMessage(error, 'Không cập nhật được trạng thái tài khoản'));
        } finally {
            setBusyId(null);
        }
    };

    const columns = [
        {
            title: 'Tên đăng nhập',
            dataIndex: 'username',
            sorter: byText('username'),
            render: (text) => (
                <Space size={6}>
                    <Typography.Text strong>{text}</Typography.Text>
                    {text === currentUsername && <Tag>Bạn</Tag>}
                </Space>
            ),
        },
        { title: 'Họ và tên', dataIndex: 'fullName', sorter: byText('fullName') },
        { title: 'Email', dataIndex: 'email', sorter: byText('email'), render: (v) => v || '—', responsive: ['lg'] },
        {
            title: 'Vai trò',
            dataIndex: 'role',
            width: 140,
            sorter: byEnumLabel('role', ROLE),
            render: (v) => <EnumTag map={ROLE} value={v} />,
        },
        {
            title: 'Trạng thái',
            dataIndex: 'active',
            width: 140,
            sorter: byBoolean('active'),
            render: (active) => (active ? <Tag color="success">Hoạt động</Tag> : <Tag color="default">Đã khóa</Tag>),
        },
        {
            title: 'Thao tác',
            key: 'actions',
            width: 130,
            render: (_, record) => {
                if (record.username === currentUsername) return null;
                return record.active ? (
                    <Popconfirm
                        title={`Khóa tài khoản "${record.username}"?`}
                        description="Người dùng sẽ bị đăng xuất và không đăng nhập được cho tới khi mở khóa."
                        okText="Khóa"
                        okButtonProps={{ danger: true }}
                        cancelText="Hủy"
                        onConfirm={() => toggleLock(record)}
                    >
                        <Button size="small" danger icon={<LockOutlined />} loading={busyId === record.id}>
                            Khóa
                        </Button>
                    </Popconfirm>
                ) : (
                    <Button size="small" icon={<UnlockOutlined />} loading={busyId === record.id} onClick={() => toggleLock(record)}>
                        Mở khóa
                    </Button>
                );
            },
        },
    ];

    return (
        <>
            <Space style={{ marginBottom: 16, width: '100%', justifyContent: 'space-between' }}>
                <Typography.Text type="secondary">
                    Tài khoản bị khóa không đăng nhập được; phiên đang mở cũng bị chặn ngay ở lần thao tác kế tiếp.
                </Typography.Text>
                <Button icon={<ReloadOutlined />} onClick={load} loading={loading}>
                    Làm mới
                </Button>
            </Space>
            <AccountSearch value={search} onChange={setSearch} placeholder="Tìm tên đăng nhập, họ tên, email, vai trò..." />
            <Table
                rowKey="id"
                loading={loading}
                dataSource={filtered}
                columns={columns}
                locale={{ emptyText: <Empty description={search ? 'Không có tài khoản phù hợp' : 'Chưa có tài khoản nào'} /> }}
                pagination={{ pageSize: PAGE_SIZE, hideOnSinglePage: true }}
            />
        </>
    );
}

/**
 * Tài khoản (Luồng 1). Mọi vai trò: xem / sửa hồ sơ, đổi mật khẩu. ADMIN: duyệt, khóa / mở khóa tài khoản.
 * Tab quản trị hiện theo role đã lưu lúc đăng nhập; phiên cũ chưa có role thì hiện tạm và tự ẩn nếu backend trả 403.
 */
export default function UsersPage() {
    const [canApprove, setCanApprove] = useState(hasRole(['ADMIN']));
    const [pendingCount, setPendingCount] = useState(null);
    const [accountsReloadKey, setAccountsReloadKey] = useState(0);
    const hideApproval = useCallback(() => setCanApprove(false), []);
    const handleApproved = useCallback(() => setAccountsReloadKey((k) => k + 1), []);

    // Hỏi trước số tài khoản chờ duyệt: vừa hiện số trên tab, vừa biết người dùng có quyền ADMIN không.
    useEffect(() => {
        if (!hasRole(['ADMIN'])) return;
        getPendingAccounts({ page: 0, size: 1 })
            .then((result) => setPendingCount(result.totalElements))
            .catch((error) => {
                if (error?.response?.status === 403) setCanApprove(false);
            });
    }, []);

    const tabItems = [
        { key: 'profile', label: 'Hồ sơ cá nhân', children: <ProfileTab /> },
        ...(canApprove
            ? [
                  {
                      key: 'pending',
                      label: pendingCount ? `Chờ duyệt (${pendingCount})` : 'Chờ duyệt',
                      children: (
                          <PendingAccountsTab
                              onForbidden={hideApproval}
                              onCountChange={setPendingCount}
                              onApproved={handleApproved}
                          />
                      ),
                  },
                  {
                      key: 'accounts',
                      label: 'Danh sách tài khoản',
                      children: <AccountsTab onForbidden={hideApproval} reloadKey={accountsReloadKey} />,
                  },
              ]
            : []),
    ];

    return (
        <>
            <PageHeader title="Tài khoản" />
            <Card>
                <Tabs items={tabItems} />
            </Card>
        </>
    );
}
