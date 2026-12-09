import {
    DeleteOutlined,
    DownloadOutlined,
    EditOutlined,
    EyeOutlined,
    PlusOutlined,
    SearchOutlined,
    SwapOutlined,
} from '@ant-design/icons';
import {
    Button,
    Card,
    Descriptions,
    Drawer,
    Form,
    Input,
    InputNumber,
    Modal,
    Popconfirm,
    Select,
    Space,
    Table,
    Tabs,
    Tag,
    Typography,
    message,
} from 'antd';
import { useMemo, useState } from 'react';
import PageHeader from '../components/PageHeader';

const STATUS_OPTIONS = [
    { value: 'OCCUPIED', label: 'Đang ở', color: 'green' },
    { value: 'VACANT', label: 'Trống', color: 'default' },
    { value: 'MAINTENANCE', label: 'Đang sửa chữa', color: 'orange' },
];

const INITIAL_APARTMENTS = [
    {
        id: '1',
        code: 'A12-04',
        floor: 12,
        area: 78.5,
        status: 'OCCUPIED',
        owner: { name: 'Nguyễn Văn Hùng', phone: '0901234567' },
        residents: [
            { key: 'r1', name: 'Nguyễn Văn Hùng', relation: 'Chủ hộ', dob: '1982-05-14', cccd: '001082012345' },
            { key: 'r2', name: 'Trần Thị Lan', relation: 'Vợ', dob: '1985-09-20', cccd: '001185054321' },
            { key: 'r3', name: 'Nguyễn Minh Anh', relation: 'Con', dob: '2012-03-10', cccd: '-' },
        ],
        vehicles: [
            { key: 'v1', type: 'Ô tô', plate: '30A-456.78', brand: 'Toyota Camry' },
            { key: 'v2', type: 'Xe máy', plate: '29B1-123.45', brand: 'Honda SH' },
        ],
        payments: [
            { key: 'p1', period: 'Tháng 11/2026', amount: 1850000, date: '2026-11-10', status: 'Đã đóng' },
            { key: 'p2', period: 'Tháng 12/2026', amount: 1850000, date: '-', status: 'Chưa đóng' },
        ],
    },
    {
        id: '2',
        code: 'B05-09',
        floor: 5,
        area: 64.0,
        status: 'OCCUPIED',
        owner: { name: 'Trần Thị Mai', phone: '0912345678' },
        residents: [
            { key: 'r4', name: 'Trần Thị Mai', relation: 'Chủ hộ', dob: '1990-11-02', cccd: '001190098765' },
        ],
        vehicles: [
            { key: 'v3', type: 'Xe máy', plate: '29C1-888.99', brand: 'Honda Vision' },
        ],
        payments: [
            { key: 'p3', period: 'Tháng 12/2026', amount: 1200000, date: '2026-12-05', status: 'Đã đóng' },
        ],
    },
    {
        id: '3',
        code: 'A08-02',
        floor: 8,
        area: 92.0,
        status: 'VACANT',
        owner: null,
        residents: [],
        vehicles: [],
        payments: [],
    },
    {
        id: '4',
        code: 'C11-06',
        floor: 11,
        area: 55.5,
        status: 'MAINTENANCE',
        owner: { name: 'Phạm Minh Tuấn', phone: '0987654321' },
        residents: [],
        vehicles: [],
        payments: [
            { key: 'p4', period: 'Tháng 10/2026', amount: 950000, date: '2026-10-12', status: 'Đã đóng' },
        ],
    },
    {
        id: '5',
        code: 'A03-01',
        floor: 3,
        area: 68.0,
        status: 'OCCUPIED',
        owner: { name: 'Đỗ Thị Hạnh', phone: '0903456789' },
        residents: [
            { key: 'r5', name: 'Đỗ Thị Hạnh', relation: 'Chủ hộ', dob: '1979-08-11', cccd: '001179011223' },
            { key: 'r6', name: 'Vũ Văn Minh', relation: 'Chồng', dob: '1977-04-02', cccd: '001077033445' },
        ],
        vehicles: [{ key: 'v4', type: 'Xe máy', plate: '29D1-456.12', brand: 'Honda Lead' }],
        payments: [{ key: 'p5', period: 'Tháng 12/2026', amount: 1450000, date: '2026-12-03', status: 'Đã đóng' }],
    },
    {
        id: '6',
        code: 'B09-05',
        floor: 9,
        area: 84.0,
        status: 'OCCUPIED',
        owner: { name: 'Hoàng Quốc Bảo', phone: '0918765432' },
        residents: [
            { key: 'r7', name: 'Hoàng Quốc Bảo', relation: 'Chủ hộ', dob: '1988-12-25', cccd: '001088077889' },
        ],
        vehicles: [{ key: 'v5', type: 'Ô tô', plate: '30G-999.88', brand: 'Mazda CX-5' }],
        payments: [{ key: 'p6', period: 'Tháng 12/2026', amount: 2250000, date: '-', status: 'Chưa đóng' }],
    },
    {
        id: '7',
        code: 'C15-08',
        floor: 15,
        area: 105.0,
        status: 'OCCUPIED',
        owner: { name: 'Bùi Thanh Tùng', phone: '0932112233' },
        residents: [
            { key: 'r8', name: 'Bùi Thanh Tùng', relation: 'Chủ hộ', dob: '1980-01-19', cccd: '001080055667' },
        ],
        vehicles: [],
        payments: [{ key: 'p7', period: 'Tháng 12/2026', amount: 1980000, date: '2026-12-04', status: 'Đã đóng' }],
    },
    {
        id: '8',
        code: 'B02-03',
        floor: 2,
        area: 52.0,
        status: 'VACANT',
        owner: null,
        residents: [],
        vehicles: [],
        payments: [],
    },
];

const formatCurrency = (val) =>
    new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(val);

export default function ApartmentsPage() {
    const [apartments, setApartments] = useState(INITIAL_APARTMENTS);
    const [search, setSearch] = useState('');
    const [floorFilter, setFloorFilter] = useState(undefined);
    const [statusFilter, setStatusFilter] = useState(undefined);
    const [areaFilter, setAreaFilter] = useState(undefined);

    const [formOpen, setFormOpen] = useState(false);
    const [editingApt, setEditingApt] = useState(null);
    const [detailApt, setDetailApt] = useState(null);
    const [transferApt, setTransferApt] = useState(null);

    const [form] = Form.useForm();
    const [transferForm] = Form.useForm();

    const floorOptions = useMemo(() => {
        const floors = Array.from(new Set(apartments.map((a) => a.floor))).sort((a, b) => a - b);
        return floors.map((f) => ({ value: f, label: `Tầng ${f}` }));
    }, [apartments]);

    const filteredData = useMemo(() => {
        return apartments.filter((item) => {
            const q = search.trim().toLowerCase();
            const matchSearch =
                !q ||
                item.code.toLowerCase().includes(q) ||
                (item.owner?.name || '').toLowerCase().includes(q);
            const matchFloor = floorFilter === undefined || item.floor === floorFilter;
            const matchStatus = statusFilter === undefined || item.status === statusFilter;
            let matchArea = true;
            if (areaFilter === 'small') matchArea = item.area < 60;
            if (areaFilter === 'medium') matchArea = item.area >= 60 && item.area <= 80;
            if (areaFilter === 'large') matchArea = item.area > 80;
            return matchSearch && matchFloor && matchStatus && matchArea;
        });
    }, [apartments, search, floorFilter, statusFilter, areaFilter]);

    const openCreateModal = () => {
        setEditingApt(null);
        form.resetFields();
        form.setFieldsValue({ status: 'VACANT', floor: 1, area: 65 });
        setFormOpen(true);
    };

    const openEditModal = (record) => {
        setEditingApt(record);
        form.setFieldsValue({
            code: record.code,
            floor: record.floor,
            area: record.area,
            status: record.status,
        });
        setFormOpen(true);
    };

    const handleSaveApartment = (values) => {
        if (editingApt) {
            setApartments((prev) =>
                prev.map((item) => (item.id === editingApt.id ? { ...item, ...values } : item))
            );
            message.success(`Đã cập nhật căn hộ ${values.code}`);
        } else {
            const newApt = {
                id: String(Date.now()),
                ...values,
                owner: null,
                residents: [],
                vehicles: [],
                payments: [],
            };
            setApartments((prev) => [newApt, ...prev]);
            message.success(`Đã thêm căn hộ ${values.code}`);
        }
        setFormOpen(false);
    };

    const handleDelete = (id, code) => {
        setApartments((prev) => prev.filter((item) => item.id !== id));
        message.success(`Đã xóa căn hộ ${code}`);
    };

    const openTransferModal = (record) => {
        setTransferApt(record);
        transferForm.setFieldsValue({
            ownerName: record.owner?.name || '',
            ownerPhone: record.owner?.phone || '',
            note: '',
        });
    };

    const handleTransferOwner = (values) => {
        setApartments((prev) =>
            prev.map((item) =>
                item.id === transferApt.id
                    ? {
                          ...item,
                          status: 'OCCUPIED',
                          owner: { name: values.ownerName.trim(), phone: values.ownerPhone.trim() },
                      }
                    : item
            )
        );
        message.success(`Đã cập nhật chủ hộ cho căn ${transferApt.code}`);
        setTransferApt(null);
    };

    const handleExportExcel = () => {
        const headers = ['Mã căn', 'Tầng', 'Diện tích (m2)', 'Trạng thái', 'Chủ hộ', 'SĐT chủ hộ', 'Số nhân khẩu'];
        const rows = filteredData.map((item) => {
            const statusLabel = STATUS_OPTIONS.find((s) => s.value === item.status)?.label || item.status;
            return [
                item.code,
                item.floor,
                item.area,
                statusLabel,
                item.owner?.name || 'Chưa có',
                item.owner?.phone || '-',
                item.residents.length,
            ];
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
        link.setAttribute('download', 'danh-sach-can-ho-bluemoon.csv');
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
        URL.revokeObjectURL(url);
        message.success('Đã xuất danh sách căn hộ (CSV/Excel)');
    };

    const columns = [
        {
            title: 'Mã căn',
            dataIndex: 'code',
            key: 'code',
            render: (text) => <Typography.Text strong>{text}</Typography.Text>,
        },
        {
            title: 'Tầng',
            dataIndex: 'floor',
            key: 'floor',
            render: (f) => `Tầng ${f}`,
        },
        {
            title: 'Diện tích',
            dataIndex: 'area',
            key: 'area',
            render: (a) => `${a} m²`,
        },
        {
            title: 'Chủ hộ',
            key: 'owner',
            render: (_, record) =>
                record.owner ? (
                    <div>
                        <div>{record.owner.name}</div>
                        <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                            {record.owner.phone}
                        </Typography.Text>
                    </div>
                ) : (
                    <Typography.Text type="secondary">Chưa có</Typography.Text>
                ),
        },
        {
            title: 'Trạng thái',
            dataIndex: 'status',
            key: 'status',
            render: (status) => {
                const opt = STATUS_OPTIONS.find((s) => s.value === status);
                return <Tag color={opt?.color}>{opt?.label || status}</Tag>;
            },
        },
        {
            title: 'Thao tác',
            key: 'actions',
            width: 220,
            render: (_, record) => (
                <Space size="small">
                    <Button
                        type="text"
                        icon={<EyeOutlined />}
                        title="Chi tiết"
                        onClick={() => setDetailApt(record)}
                    />
                    <Button
                        type="text"
                        icon={<SwapOutlined />}
                        title="Gán / Đổi chủ hộ"
                        onClick={() => openTransferModal(record)}
                    />
                    <Button
                        type="text"
                        icon={<EditOutlined />}
                        title="Sửa"
                        onClick={() => openEditModal(record)}
                    />
                    <Popconfirm
                        title={`Xóa căn hộ ${record.code}?`}
                        onConfirm={() => handleDelete(record.id, record.code)}
                        okText="Xóa"
                        cancelText="Hủy"
                    >
                        <Button type="text" danger icon={<DeleteOutlined />} title="Xóa" />
                    </Popconfirm>
                </Space>
            ),
        },
    ];

    return (
        <>
            <PageHeader
                title="Quản lý căn hộ"
                extra={
                    <Space wrap>
                        <Button icon={<DownloadOutlined />} onClick={handleExportExcel}>
                            Xuất Excel
                        </Button>
                        <Button type="primary" icon={<PlusOutlined />} onClick={openCreateModal}>
                            Thêm căn hộ
                        </Button>
                    </Space>
                }
            />

            <Card>
                <Space wrap style={{ marginBottom: 16, width: '100%' }}>
                    <Input
                        placeholder="Tìm mã căn hoặc chủ hộ..."
                        prefix={<SearchOutlined />}
                        allowClear
                        value={search}
                        onChange={(e) => setSearch(e.target.value)}
                        style={{ width: 220 }}
                    />
                    <Select
                        placeholder="Lọc theo tầng"
                        allowClear
                        value={floorFilter}
                        onChange={setFloorFilter}
                        options={floorOptions}
                        style={{ width: 140 }}
                    />
                    <Select
                        placeholder="Trạng thái"
                        allowClear
                        value={statusFilter}
                        onChange={setStatusFilter}
                        options={STATUS_OPTIONS}
                        style={{ width: 160 }}
                    />
                    <Select
                        placeholder="Diện tích"
                        allowClear
                        value={areaFilter}
                        onChange={setAreaFilter}
                        options={[
                            { value: 'small', label: 'Dưới 60 m²' },
                            { value: 'medium', label: '60 - 80 m²' },
                            { value: 'large', label: 'Trên 80 m²' },
                        ]}
                        style={{ width: 150 }}
                    />
                </Space>

                <Table
                    rowKey="id"
                    dataSource={filteredData}
                    columns={columns}
                    pagination={{ pageSize: 8, showSizeChanger: true }}
                />
            </Card>

            {/* Modal Thêm / Sửa căn hộ */}
            <Modal
                title={editingApt ? `Sửa căn hộ ${editingApt.code}` : 'Thêm căn hộ mới'}
                open={formOpen}
                onCancel={() => setFormOpen(false)}
                footer={null}
                destroyOnClose
            >
                <Form form={form} layout="vertical" onFinish={handleSaveApartment}>
                    <Form.Item
                        name="code"
                        label="Mã căn hộ"
                        rules={[{ required: true, whitespace: true, message: 'Vui lòng nhập mã căn' }]}
                    >
                        <Input placeholder="VD: A12-04" />
                    </Form.Item>
                    <Form.Item
                        name="floor"
                        label="Tầng"
                        rules={[{ required: true, message: 'Vui lòng nhập tầng' }]}
                    >
                        <InputNumber min={1} max={50} style={{ width: '100%' }} />
                    </Form.Item>
                    <Form.Item
                        name="area"
                        label="Diện tích (m²)"
                        rules={[{ required: true, message: 'Vui lòng nhập diện tích' }]}
                    >
                        <InputNumber min={20} max={500} step={0.5} style={{ width: '100%' }} />
                    </Form.Item>
                    <Form.Item
                        name="status"
                        label="Trạng thái"
                        rules={[{ required: true, message: 'Vui lòng chọn trạng thái' }]}
                    >
                        <Select options={STATUS_OPTIONS} />
                    </Form.Item>
                    <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
                        <Button onClick={() => setFormOpen(false)}>Hủy</Button>
                        <Button type="primary" htmlType="submit">
                            {editingApt ? 'Lưu thay đổi' : 'Thêm căn hộ'}
                        </Button>
                    </div>
                </Form>
            </Modal>

            {/* Modal Gán / Đổi chủ hộ */}
            <Modal
                title={`Gán / Chuyển nhượng chủ hộ — ${transferApt?.code || ''}`}
                open={Boolean(transferApt)}
                onCancel={() => setTransferApt(null)}
                footer={null}
                destroyOnClose
            >
                <Form form={transferForm} layout="vertical" onFinish={handleTransferOwner}>
                    <Form.Item
                        name="ownerName"
                        label="Họ tên chủ hộ mới"
                        rules={[{ required: true, whitespace: true, message: 'Vui lòng nhập tên chủ hộ' }]}
                    >
                        <Input placeholder="Nhập họ tên chủ hộ" />
                    </Form.Item>
                    <Form.Item
                        name="ownerPhone"
                        label="Số điện thoại"
                        rules={[{ required: true, whitespace: true, message: 'Vui lòng nhập số điện thoại' }]}
                    >
                        <Input placeholder="VD: 0901234567" />
                    </Form.Item>
                    <Form.Item name="note" label="Ghi chú chuyển nhượng">
                        <Input.TextArea rows={2} placeholder="Thông tin hợp đồng / ngày bàn giao..." />
                    </Form.Item>
                    <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
                        <Button onClick={() => setTransferApt(null)}>Hủy</Button>
                        <Button type="primary" htmlType="submit">
                            Xác nhận
                        </Button>
                    </div>
                </Form>
            </Modal>

            {/* Drawer Chi tiết căn hộ */}
            <Drawer
                title={`Chi tiết căn hộ ${detailApt?.code || ''}`}
                open={Boolean(detailApt)}
                onClose={() => setDetailApt(null)}
                width={640}
            >
                {detailApt && (
                    <>
                        <Descriptions bordered size="small" column={2} style={{ marginBottom: 16 }}>
                            <Descriptions.Item label="Mã căn">{detailApt.code}</Descriptions.Item>
                            <Descriptions.Item label="Tầng">Tầng {detailApt.floor}</Descriptions.Item>
                            <Descriptions.Item label="Diện tích">{detailApt.area} m²</Descriptions.Item>
                            <Descriptions.Item label="Trạng thái">
                                {STATUS_OPTIONS.find((s) => s.value === detailApt.status)?.label}
                            </Descriptions.Item>
                            <Descriptions.Item label="Chủ hộ" span={2}>
                                {detailApt.owner
                                    ? `${detailApt.owner.name} (${detailApt.owner.phone})`
                                    : 'Chưa có chủ hộ'}
                            </Descriptions.Item>
                        </Descriptions>

                        <Tabs
                            items={[
                                {
                                    key: 'residents',
                                    label: `Nhân khẩu (${detailApt.residents.length})`,
                                    children: (
                                        <Table
                                            size="small"
                                            pagination={false}
                                            dataSource={detailApt.residents}
                                            locale={{ emptyText: 'Chưa có nhân khẩu' }}
                                            columns={[
                                                { title: 'Họ tên', dataIndex: 'name', key: 'name' },
                                                { title: 'Quan hệ', dataIndex: 'relation', key: 'relation' },
                                                { title: 'Ngày sinh', dataIndex: 'dob', key: 'dob' },
                                                { title: 'CCCD', dataIndex: 'cccd', key: 'cccd' },
                                            ]}
                                        />
                                    ),
                                },
                                {
                                    key: 'vehicles',
                                    label: `Phương tiện (${detailApt.vehicles.length})`,
                                    children: (
                                        <Table
                                            size="small"
                                            pagination={false}
                                            dataSource={detailApt.vehicles}
                                            locale={{ emptyText: 'Chưa có phương tiện' }}
                                            columns={[
                                                { title: 'Loại xe', dataIndex: 'type', key: 'type' },
                                                { title: 'Biển số', dataIndex: 'plate', key: 'plate' },
                                                { title: 'Hãng/Mẫu', dataIndex: 'brand', key: 'brand' },
                                            ]}
                                        />
                                    ),
                                },
                                {
                                    key: 'payments',
                                    label: `Lịch sử đóng phí (${detailApt.payments.length})`,
                                    children: (
                                        <Table
                                            size="small"
                                            pagination={false}
                                            dataSource={detailApt.payments}
                                            locale={{ emptyText: 'Chưa có lịch sử đóng phí' }}
                                            columns={[
                                                { title: 'Kỳ thu', dataIndex: 'period', key: 'period' },
                                                {
                                                    title: 'Số tiền',
                                                    dataIndex: 'amount',
                                                    key: 'amount',
                                                    render: (v) => formatCurrency(v),
                                                },
                                                { title: 'Ngày đóng', dataIndex: 'date', key: 'date' },
                                                {
                                                    title: 'Trạng thái',
                                                    dataIndex: 'status',
                                                    key: 'status',
                                                    render: (s) => (
                                                        <Tag color={s === 'Đã đóng' ? 'green' : 'red'}>{s}</Tag>
                                                    ),
                                                },
                                            ]}
                                        />
                                    ),
                                },
                            ]}
                        />
                    </>
                )}
            </Drawer>
        </>
    );
}
