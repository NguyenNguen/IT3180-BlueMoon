import { CheckOutlined, EditOutlined, KeyOutlined, ReloadOutlined } from '@ant-design/icons';
import { App, Button, Card, Descriptions, Empty, Space, Table, Tabs, Typography } from 'antd';
import { useCallback, useEffect, useState } from 'react';
import { getErrorMessage } from '../api/axiosClient';
import { approveAccount, changePassword, getPendingAccounts, getProfile, updateProfile } from '../api/authApi';
import ApproveAccountModal from '../components/ApproveAccountModal';
import ChangePasswordModal from '../components/ChangePasswordModal';
import PageHeader from '../components/PageHeader';
import ProfileFormModal from '../components/ProfileFormModal';
import { getCurrentUser, hasRole } from '../utils/auth';
import { ROLE } from '../utils/enums';

const PAGE_SIZE = 10;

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
function PendingAccountsTab({ onForbidden, onCountChange }) {
    const { message } = App.useApp();
    const [data, setData] = useState({ items: [], totalElements: 0 });
    const [page, setPage] = useState(0);
    const [loading, setLoading] = useState(false);
    const [approving, setApproving] = useState(null);

    const load = useCallback(async () => {
        setLoading(true);
        try {
            const result = await getPendingAccounts({ page, size: PAGE_SIZE });
            // Trang hiện tại trống (vừa duyệt hết) thì lùi về trang trước
            if (!result.items.length && page > 0) {
                setPage(page - 1);
                return;
            }
            setData(result);
            onCountChange(result.totalElements);
        } catch (error) {
            if (error?.response?.status === 403) onForbidden();
            else message.error(getErrorMessage(error, 'Không tải được danh sách chờ duyệt'));
        } finally {
            setLoading(false);
        }
    }, [page, message, onForbidden, onCountChange]);

    useEffect(() => {
        load();
    }, [load]);

    const handleApprove = async ({ role }) => {
        await approveAccount(approving.id, role);
        message.success(`Đã duyệt "${approving.username}" với vai trò ${ROLE[role].label}`);
        setApproving(null);
        load();
    };

    const columns = [
        { title: 'Tên đăng nhập', dataIndex: 'username', render: (text) => <Typography.Text strong>{text}</Typography.Text> },
        { title: 'Họ và tên', dataIndex: 'fullName' },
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
            <Table
                rowKey="id"
                loading={loading}
                dataSource={data.items}
                columns={columns}
                locale={{ emptyText: <Empty description="Không có tài khoản nào chờ duyệt" /> }}
                pagination={{
                    current: page + 1,
                    pageSize: PAGE_SIZE,
                    total: data.totalElements,
                    onChange: (p) => setPage(p - 1),
                    hideOnSinglePage: true,
                }}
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
 * Tài khoản (Luồng 1). Mọi vai trò: xem / sửa hồ sơ, đổi mật khẩu. ADMIN: duyệt tài khoản đăng ký.
 * Backend chưa trả role của người đăng nhập, nên tab duyệt hiện khi chưa rõ role và tự ẩn nếu backend trả 403.
 */
export default function UsersPage() {
    const [canApprove, setCanApprove] = useState(hasRole(['ADMIN']));
    const [pendingCount, setPendingCount] = useState(null);
    const hideApproval = useCallback(() => setCanApprove(false), []);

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
                      children: <PendingAccountsTab onForbidden={hideApproval} onCountChange={setPendingCount} />,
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
