import {
    DeleteOutlined,
    DownloadOutlined,
    EditOutlined,
    FileTextOutlined,
    HistoryOutlined,
    PlusOutlined,
    SearchOutlined,
} from '@ant-design/icons';
import {
    Button,
    Card,
    DatePicker,
    Descriptions,
    Drawer,
    Form,
    Input,
    Modal,
    Popconfirm,
    Select,
    Space,
    Table,
    Tabs,
    Tag,
    Timeline,
    Typography,
    message,
} from 'antd';
import dayjs from 'dayjs';
import { useEffect, useMemo, useState } from 'react';
import PageHeader from '../components/PageHeader';
import residentApi from '../api/residentApi';
import { getErrorMessage } from '../api/client';

const GENDER_OPTIONS = [
    { value: 'Nam', label: 'Nam' },
    { value: 'Nữ', label: 'Nữ' },
    { value: 'Khác', label: 'Khác' },
];

const CHANGE_TYPES = [
    { value: 'BIRTH', label: 'Khai sinh', color: 'green' },
    { value: 'DEATH', label: 'Khai tử', color: 'default' },
    { value: 'MOVE_IN', label: 'Chuyển đến', color: 'blue' },
    { value: 'MOVE_OUT', label: 'Chuyển đi', color: 'orange' },
    { value: 'TEMP_RESIDENCE', label: 'Tạm trú', color: 'cyan' },
    { value: 'TEMP_ABSENCE', label: 'Tạm vắng', color: 'purple' },
];

const INITIAL_RESIDENTS = [
    {
        id: 'r1',
        fullName: 'Nguyễn Văn Hùng',
        dob: '1982-05-14',
        gender: 'Nam',
        cccd: '001082012345',
        apartment: 'A12-04',
        relation: 'Chủ hộ',
        occupation: 'Kỹ sư phần mềm',
    },
    {
        id: 'r2',
        fullName: 'Trần Thị Lan',
        dob: '1985-09-20',
        gender: 'Nữ',
        cccd: '001185054321',
        apartment: 'A12-04',
        relation: 'Vợ',
        occupation: 'Kế toán',
    },
    {
        id: 'r3',
        fullName: 'Nguyễn Minh Anh',
        dob: '2012-03-10',
        gender: 'Nữ',
        cccd: '',
        apartment: 'A12-04',
        relation: 'Con',
        occupation: 'Học sinh',
    },
    {
        id: 'r4',
        fullName: 'Trần Thị Mai',
        dob: '1990-11-02',
        gender: 'Nữ',
        cccd: '001190098765',
        apartment: 'B05-09',
        relation: 'Chủ hộ',
        occupation: 'Giáo viên',
    },
    {
        id: 'r5',
        fullName: 'Đỗ Thị Hạnh',
        dob: '1979-08-11',
        gender: 'Nữ',
        cccd: '001179011223',
        apartment: 'A03-01',
        relation: 'Chủ hộ',
        occupation: 'Bác sĩ',
    },
    {
        id: 'r6',
        fullName: 'Vũ Văn Minh',
        dob: '1977-04-02',
        gender: 'Nam',
        cccd: '001077033445',
        apartment: 'A03-01',
        relation: 'Chồng',
        occupation: 'Kiến trúc sư',
    },
    {
        id: 'r7',
        fullName: 'Hoàng Quốc Bảo',
        dob: '1988-12-25',
        gender: 'Nam',
        cccd: '001088077889',
        apartment: 'B09-05',
        relation: 'Chủ hộ',
        occupation: 'Kinh doanh',
    },
    {
        id: 'r8',
        fullName: 'Bùi Thanh Tùng',
        dob: '1980-01-19',
        gender: 'Nam',
        cccd: '001080055667',
        apartment: 'C15-08',
        relation: 'Chủ hộ',
        occupation: 'Giảng viên',
    },
];

const INITIAL_CHANGES = [
    {
        id: 'c1',
        residentId: 'r1',
        residentName: 'Nguyễn Văn Hùng',
        apartment: 'A12-04',
        type: 'MOVE_IN',
        startDate: '2024-01-15',
        endDate: '',
        reason: 'Nhận bàn giao căn hộ và đăng ký thường trú',
    },
    {
        id: 'c2',
        residentId: 'r4',
        residentName: 'Trần Thị Mai',
        apartment: 'B05-09',
        type: 'TEMP_ABSENCE',
        startDate: '2026-12-01',
        endDate: '2026-12-20',
        reason: 'Đi công tác tại TP.HCM',
    },
    {
        id: 'c3',
        residentId: 'r5',
        residentName: 'Đỗ Thị Hạnh',
        apartment: 'A03-01',
        type: 'TEMP_RESIDENCE',
        startDate: '2026-10-01',
        endDate: '2027-10-01',
        reason: 'Đăng ký tạm trú dài hạn theo hộ khẩu',
    },
    {
        id: 'c4',
        residentId: 'r7',
        residentName: 'Hoàng Quốc Bảo',
        apartment: 'B09-05',
        type: 'MOVE_IN',
        startDate: '2026-09-10',
        endDate: '',
        reason: 'Chuyển đến sinh sống tại căn hộ B09-05',
    },
];

const mapResident = (r) => ({
    id: String(r.id),
    fullName: r.fullName ?? r.full_name ?? '',
    cccd: r.identityNumber ?? r.cccd ?? r.idNumber ?? '',
    dob: r.dateOfBirth ?? r.dob ?? '',
    gender: r.gender ?? 'Nam',
    apartment: r.apartmentCode ?? r.apartment_code ?? r.apartment ?? '',
    relation: r.relationship ?? r.relation ?? '',
    phone: r.phone ?? '',
});

export default function ResidentsPage() {
    const [residents, setResidents] = useState([]);
    const [changes, setChanges] = useState([]);
    const [loading, setLoading] = useState(false);
    const [search, setSearch] = useState('');

    const fetchResidents = async () => {
        setLoading(true);
        try {
            const data = await residentApi.getAll({ page: 0, size: 100 });
            const list = Array.isArray(data) ? data : data?.content || [];
            setResidents(list.map(mapResident));
        } catch (err) {
            message.error(getErrorMessage(err));
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        fetchResidents();
    }, []);

    const [residentModalOpen, setResidentModalOpen] = useState(false);
    const [editingResident, setEditingResident] = useState(null);
    const [changeModalOpen, setChangeModalOpen] = useState(false);
    const [historyResident, setHistoryResident] = useState(null);

    const [residentForm] = Form.useForm();
    const [changeForm] = Form.useForm();

    const filteredResidents = useMemo(() => {
        const q = search.trim().toLowerCase();
        if (!q) return residents;
        return residents.filter(
            (r) =>
                r.fullName.toLowerCase().includes(q) ||
                (r.cccd || '').toLowerCase().includes(q) ||
                r.apartment.toLowerCase().includes(q)
        );
    }, [residents, search]);

    const openCreateResident = () => {
        setEditingResident(null);
        residentForm.resetFields();
        residentForm.setFieldsValue({ gender: 'Nam' });
        setResidentModalOpen(true);
    };

    const openEditResident = (record) => {
        setEditingResident(record);
        residentForm.setFieldsValue({
            ...record,
            dob: record.dob ? dayjs(record.dob) : null,
        });
        setResidentModalOpen(true);
    };

    const handleSaveResident = async (values) => {
        const payload = {
            ...values,
            dob: values.dob ? values.dob.format('YYYY-MM-DD') : '',
        };
        try {
            if (editingResident) {
                await residentApi.update(editingResident.id, payload);
                message.success(`Đã cập nhật nhân khẩu ${payload.fullName}`);
            } else {
                await residentApi.create(payload);
                message.success(`Đã thêm nhân khẩu ${payload.fullName}`);
            }
            setResidentModalOpen(false);
            fetchResidents();
        } catch (err) {
            message.error(getErrorMessage(err));
        }
    };

    const handleDeleteResident = (id, name) => {
        setResidents((prev) => prev.filter((r) => r.id !== id));
        message.success(`Đã xóa nhân khẩu ${name}`);
    };

    const handleAddChange = async (values) => {
        const res = residents.find((r) => r.id === values.residentId);
        const payload = {
            type: values.type,
            startDate: values.startDate ? values.startDate.format('YYYY-MM-DD') : '',
            endDate: values.endDate ? values.endDate.format('YYYY-MM-DD') : '',
            reason: values.reason || '',
        };
        try {
            await residentApi.createResidencyEvent(values.residentId, payload);
            const newChange = {
                id: String(Date.now()),
                residentId: values.residentId,
                residentName: res?.fullName || '',
                apartment: res?.apartment || '',
                ...payload,
            };
            setChanges((prev) => [newChange, ...prev]);
            message.success('Đã ghi nhận biến động nhân khẩu');
            changeForm.resetFields();
            setChangeModalOpen(false);
        } catch (err) {
            message.error(getErrorMessage(err));
        }
    };

    const handleExportReport = () => {
        const headers = ['Họ tên', 'Căn hộ', 'Loại biến động', 'Ngày bắt đầu', 'Ngày kết thúc', 'Lý do'];
        const rows = changes.map((c) => {
            const label = CHANGE_TYPES.find((t) => t.value === c.type)?.label || c.type;
            return [c.residentName, c.apartment, label, c.startDate, c.endDate || '-', c.reason];
        });
        const csvContent =
            '\uFEFF' +
            [headers, ...rows]
                .map((row) => row.map((cell) => `"${String(cell).replace(/"/g, '""')}"`).join(','))
                .join('\n');

        const blob = new Blob([csvContent], { type: 'text/csv;charset=utf-8;' });
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.setAttribute('download', 'bao-cao-bien-dong-nhan-khau.csv');
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
        URL.revokeObjectURL(url);
        message.success('Đã xuất báo cáo biến động nhân khẩu');
    };

    const handleExportCertificate = (resident) => {
        const content = [
            'CỘNG HÒA XÃ HỘI CHỦ NGHĨA VIỆT NAM',
            'Độc lập - Tự do - Hạnh phúc',
            '----------------------------------------',
            'GIẤY XÁC NHẬN THÔNG TIN CƯ TRÚ (MẪU)',
            `Ban Quản trị Chung cư BlueMoon xác nhận:`,
            `- Họ và tên: ${resident.fullName}`,
            `- Ngày sinh: ${resident.dob || '-'}`,
            `- Giới tính: ${resident.gender}`,
            `- Số CCCD: ${resident.cccd || 'Chưa cấp'}`,
            `- Căn hộ: ${resident.apartment}`,
            `- Quan hệ với chủ hộ: ${resident.relation}`,
            `- Nghề nghiệp: ${resident.occupation || '-'}`,
            `Ngày xuất: ${dayjs().format('DD/MM/YYYY')}`,
        ].join('\n');

        const blob = new Blob(['\uFEFF' + content], { type: 'text/plain;charset=utf-8;' });
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.setAttribute('download', `giay-xac-nhan-${resident.fullName}.txt`);
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
        URL.revokeObjectURL(url);
        message.success(`Đã xuất giấy xác nhận cho ${resident.fullName}`);
    };

    const residentColumns = [
        {
            title: 'Họ và tên',
            dataIndex: 'fullName',
            key: 'fullName',
            render: (text) => <Typography.Text strong>{text}</Typography.Text>,
        },
        { title: 'Ngày sinh', dataIndex: 'dob', key: 'dob' },
        { title: 'Giới tính', dataIndex: 'gender', key: 'gender' },
        {
            title: 'CCCD',
            dataIndex: 'cccd',
            key: 'cccd',
            render: (val) => val || <Typography.Text type="secondary">-</Typography.Text>,
        },
        {
            title: 'Căn hộ',
            dataIndex: 'apartment',
            key: 'apartment',
            render: (apt) => <Tag color="blue">{apt}</Tag>,
        },
        { title: 'Quan hệ', dataIndex: 'relation', key: 'relation' },
        { title: 'Nghề nghiệp', dataIndex: 'occupation', key: 'occupation' },
        {
            title: 'Thao tác',
            key: 'actions',
            width: 170,
            render: (_, record) => (
                <Space size="small">
                    <Button
                        type="text"
                        icon={<HistoryOutlined />}
                        title="Lịch sử biến động"
                        onClick={() => setHistoryResident(record)}
                    />
                    <Button
                        type="text"
                        icon={<EditOutlined />}
                        title="Sửa"
                        onClick={() => openEditResident(record)}
                    />
                    <Popconfirm
                        title={`Xóa nhân khẩu ${record.fullName}?`}
                        onConfirm={() => handleDeleteResident(record.id, record.fullName)}
                        okText="Xóa"
                        cancelText="Hủy"
                    >
                        <Button type="text" danger icon={<DeleteOutlined />} title="Xóa" />
                    </Popconfirm>
                </Space>
            ),
        },
    ];

    const changeColumns = [
        {
            title: 'Nhân khẩu',
            dataIndex: 'residentName',
            key: 'residentName',
            render: (text) => <Typography.Text strong>{text}</Typography.Text>,
        },
        {
            title: 'Căn hộ',
            dataIndex: 'apartment',
            key: 'apartment',
            render: (apt) => <Tag color="blue">{apt}</Tag>,
        },
        {
            title: 'Loại biến động',
            dataIndex: 'type',
            key: 'type',
            render: (type) => {
                const opt = CHANGE_TYPES.find((t) => t.value === type);
                return <Tag color={opt?.color}>{opt?.label || type}</Tag>;
            },
        },
        { title: 'Ngày bắt đầu', dataIndex: 'startDate', key: 'startDate' },
        {
            title: 'Ngày kết thúc',
            dataIndex: 'endDate',
            key: 'endDate',
            render: (d) => d || '-',
        },
        { title: 'Lý do', dataIndex: 'reason', key: 'reason' },
    ];

    const residentHistory = useMemo(() => {
        if (!historyResident) return [];
        return changes.filter((c) => c.residentId === historyResident.id);
    }, [historyResident, changes]);

    return (
        <>
            <PageHeader
                title="Quản lý nhân khẩu"
                extra={
                    <Space wrap>
                        <Button icon={<DownloadOutlined />} onClick={handleExportReport}>
                            Xuất báo cáo
                        </Button>
                        <Button icon={<PlusOutlined />} onClick={() => setChangeModalOpen(true)}>
                            Ghi nhận biến động
                        </Button>
                        <Button type="primary" icon={<PlusOutlined />} onClick={openCreateResident}>
                            Thêm nhân khẩu
                        </Button>
                    </Space>
                }
            />

            <Card>
                <Tabs
                    items={[
                        {
                            key: 'list',
                            label: 'Danh sách nhân khẩu',
                            children: (
                                <>
                                    <Input
                                        placeholder="Tìm theo tên, CCCD, mã căn hộ..."
                                        prefix={<SearchOutlined />}
                                        allowClear
                                        value={search}
                                        onChange={(e) => setSearch(e.target.value)}
                                        style={{ width: 280, marginBottom: 16 }}
                                    />
                                    <Table
                                        rowKey="id"
                                        loading={loading}
                                        dataSource={filteredResidents}
                                        columns={residentColumns}
                                        pagination={{ pageSize: 8, showSizeChanger: true }}
                                    />
                                </>
                            ),
                        },
                        {
                            key: 'changes',
                            label: `Biến động nhân khẩu (${changes.length})`,
                            children: (
                                <Table
                                    rowKey="id"
                                    dataSource={changes}
                                    columns={changeColumns}
                                    pagination={{ pageSize: 8 }}
                                />
                            ),
                        },
                    ]}
                />
            </Card>

            {/* Modal Thêm / Sửa nhân khẩu */}
            <Modal
                title={editingResident ? `Sửa nhân khẩu: ${editingResident.fullName}` : 'Thêm nhân khẩu'}
                open={residentModalOpen}
                onCancel={() => setResidentModalOpen(false)}
                footer={null}
                destroyOnClose
            >
                <Form form={residentForm} layout="vertical" onFinish={handleSaveResident}>
                    <Form.Item
                        name="fullName"
                        label="Họ và tên"
                        rules={[{ required: true, whitespace: true, message: 'Vui lòng nhập họ tên' }]}
                    >
                        <Input placeholder="Nguyễn Văn A" />
                    </Form.Item>
                    <Space style={{ width: '100%' }} size={12}>
                        <Form.Item name="dob" label="Ngày sinh" style={{ flex: 1 }}>
                            <DatePicker format="YYYY-MM-DD" style={{ width: '100%' }} />
                        </Form.Item>
                        <Form.Item name="gender" label="Giới tính" style={{ width: 120 }}>
                            <Select options={GENDER_OPTIONS} />
                        </Form.Item>
                    </Space>
                    <Form.Item name="cccd" label="Số CCCD">
                        <Input placeholder="Nhập số CCCD (nếu có)" />
                    </Form.Item>
                    <Space style={{ width: '100%' }} size={12}>
                        <Form.Item
                            name="apartment"
                            label="Căn hộ"
                            rules={[{ required: true, whitespace: true, message: 'Nhập mã căn hộ' }]}
                            style={{ flex: 1 }}
                        >
                            <Input placeholder="VD: A12-04" />
                        </Form.Item>
                        <Form.Item
                            name="relation"
                            label="Quan hệ với chủ hộ"
                            rules={[{ required: true, whitespace: true, message: 'Nhập quan hệ' }]}
                            style={{ flex: 1 }}
                        >
                            <Input placeholder="Chủ hộ / Vợ / Con..." />
                        </Form.Item>
                    </Space>
                    <Form.Item name="occupation" label="Nghề nghiệp">
                        <Input placeholder="VD: Kỹ sư, Giáo viên, Học sinh..." />
                    </Form.Item>
                    <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
                        <Button onClick={() => setResidentModalOpen(false)}>Hủy</Button>
                        <Button type="primary" htmlType="submit">
                            {editingResident ? 'Lưu thay đổi' : 'Thêm nhân khẩu'}
                        </Button>
                    </div>
                </Form>
            </Modal>

            {/* Modal Ghi nhận biến động */}
            <Modal
                title="Ghi nhận biến động nhân khẩu"
                open={changeModalOpen}
                onCancel={() => setChangeModalOpen(false)}
                footer={null}
                destroyOnClose
            >
                <Form form={changeForm} layout="vertical" onFinish={handleAddChange}>
                    <Form.Item
                        name="residentId"
                        label="Nhân khẩu"
                        rules={[{ required: true, message: 'Vui lòng chọn nhân khẩu' }]}
                    >
                        <Select
                            showSearch
                            optionFilterProp="label"
                            placeholder="Chọn nhân khẩu"
                            options={residents.map((r) => ({
                                value: r.id,
                                label: `${r.fullName} (${r.apartment})`,
                            }))}
                        />
                    </Form.Item>
                    <Form.Item
                        name="type"
                        label="Loại biến động"
                        rules={[{ required: true, message: 'Vui lòng chọn loại biến động' }]}
                    >
                        <Select options={CHANGE_TYPES} placeholder="Chọn loại biến động" />
                    </Form.Item>
                    <Space style={{ width: '100%' }} size={12}>
                        <Form.Item
                            name="startDate"
                            label="Ngày bắt đầu"
                            rules={[{ required: true, message: 'Chọn ngày bắt đầu' }]}
                            style={{ flex: 1 }}
                        >
                            <DatePicker format="YYYY-MM-DD" style={{ width: '100%' }} />
                        </Form.Item>
                        <Form.Item name="endDate" label="Ngày kết thúc (nếu có)" style={{ flex: 1 }}>
                            <DatePicker format="YYYY-MM-DD" style={{ width: '100%' }} />
                        </Form.Item>
                    </Space>
                    <Form.Item name="reason" label="Lý do">
                        <Input.TextArea rows={2} placeholder="Nhập lý do biến động..." />
                    </Form.Item>
                    <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
                        <Button onClick={() => setChangeModalOpen(false)}>Hủy</Button>
                        <Button type="primary" htmlType="submit">
                            Ghi nhận
                        </Button>
                    </div>
                </Form>
            </Modal>

            {/* Drawer Lịch sử biến động theo từng người */}
            <Drawer
                title={`Lịch sử nhân khẩu: ${historyResident?.fullName || ''}`}
                open={Boolean(historyResident)}
                onClose={() => setHistoryResident(null)}
                width={520}
                extra={
                    historyResident && (
                        <Button
                            type="primary"
                            icon={<FileTextOutlined />}
                            onClick={() => handleExportCertificate(historyResident)}
                        >
                            Xuất giấy xác nhận
                        </Button>
                    )
                }
            >
                {historyResident && (
                    <>
                        <Descriptions bordered size="small" column={1} style={{ marginBottom: 20 }}>
                            <Descriptions.Item label="Căn hộ">{historyResident.apartment}</Descriptions.Item>
                            <Descriptions.Item label="CCCD">{historyResident.cccd || '-'}</Descriptions.Item>
                            <Descriptions.Item label="Quan hệ">{historyResident.relation}</Descriptions.Item>
                            <Descriptions.Item label="Nghề nghiệp">{historyResident.occupation || '-'}</Descriptions.Item>
                        </Descriptions>

                        <Typography.Title level={5}>Lịch sử biến động</Typography.Title>
                        {residentHistory.length === 0 ? (
                            <Typography.Text type="secondary">Chưa có biến động nào được ghi nhận.</Typography.Text>
                        ) : (
                            <Timeline
                                items={residentHistory.map((item) => {
                                    const opt = CHANGE_TYPES.find((t) => t.value === item.type);
                                    return {
                                        color: opt?.color || 'blue',
                                        children: (
                                            <div>
                                                <Tag color={opt?.color}>{opt?.label}</Tag>
                                                <Typography.Text strong>{item.startDate}</Typography.Text>
                                                {item.endDate && ` → ${item.endDate}`}
                                                <div style={{ marginTop: 4 }}>{item.reason}</div>
                                            </div>
                                        ),
                                    };
                                })}
                            />
                        )}
                    </>
                )}
            </Drawer>
        </>
    );
}
