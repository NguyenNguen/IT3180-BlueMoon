import {
    CarOutlined,
    EditOutlined,
    PlusOutlined,
    SearchOutlined,
    StopOutlined,
} from '@ant-design/icons';
import {
    Button,
    Card,
    Col,
    DatePicker,
    Form,
    Input,
    Modal,
    Popconfirm,
    Row,
    Select,
    Space,
    Statistic,
    Table,
    Tag,
    Typography,
    message,
} from 'antd';
import dayjs from 'dayjs';
import { useEffect, useMemo, useState } from 'react';
import PageHeader from '../components/PageHeader';
import vehicleApi from '../api/vehicleApi';
import { getErrorMessage } from '../api/client';

const VEHICLE_PRICES = {
    MOTORBIKE: { label: 'Xe máy', price: 70000, color: 'blue' },
    CAR: { label: 'Ô tô', price: 1200000, color: 'purple' },
};

const formatCurrency = (val) =>
    new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(val);

const INITIAL_VEHICLES = [
    {
        id: 'v1',
        apartment: 'A12-04',
        type: 'CAR',
        plate: '30A-456.78',
        owner: 'Nguyễn Văn Hùng',
        registeredAt: '2025-02-10',
        status: 'ACTIVE',
    },
    {
        id: 'v2',
        apartment: 'A12-04',
        type: 'MOTORBIKE',
        plate: '29B1-123.45',
        owner: 'Trần Thị Lan',
        registeredAt: '2025-02-10',
        status: 'ACTIVE',
    },
    {
        id: 'v3',
        apartment: 'B05-09',
        type: 'MOTORBIKE',
        plate: '29C1-888.99',
        owner: 'Trần Thị Mai',
        registeredAt: '2025-06-15',
        status: 'ACTIVE',
    },
    {
        id: 'v4',
        apartment: 'A03-01',
        type: 'MOTORBIKE',
        plate: '29D1-456.12',
        owner: 'Đỗ Thị Hạnh',
        registeredAt: '2025-08-20',
        status: 'ACTIVE',
    },
    {
        id: 'v5',
        apartment: 'B09-05',
        type: 'CAR',
        plate: '30G-999.88',
        owner: 'Hoàng Quốc Bảo',
        registeredAt: '2026-01-12',
        status: 'ACTIVE',
    },
    {
        id: 'v6',
        apartment: 'C15-08',
        type: 'MOTORBIKE',
        plate: '29E1-321.00',
        owner: 'Bùi Thanh Tùng',
        registeredAt: '2025-11-05',
        status: 'CANCELLED',
    },
];

const mapVehicle = (v) => ({
    id: String(v.id),
    apartment: v.apartmentCode ?? v.apartment_code ?? v.apartment ?? '',
    type: v.type ?? v.vehicleType ?? 'MOTORBIKE',
    plate: v.licensePlate ?? v.plate ?? '',
    owner: v.ownerName ?? v.owner ?? '',
    registeredAt: v.registeredAt ?? v.createdAt ?? '',
    status: v.status ?? 'ACTIVE',
});

export default function VehiclesPage() {
    const [vehicles, setVehicles] = useState([]);
    const [loading, setLoading] = useState(false);

    useEffect(() => {
        setLoading(true);
        vehicleApi
            .getAll({ page: 0, size: 100 })
            .then((data) => {
                const list = Array.isArray(data) ? data : data?.content || [];
                setVehicles(list.map(mapVehicle));
            })
            .catch((err) => message.error(getErrorMessage(err)))
            .finally(() => setLoading(false));
    }, []);
    const [search, setSearch] = useState('');
    const [modalOpen, setModalOpen] = useState(false);
    const [editingVehicle, setEditingVehicle] = useState(null);

    const [form] = Form.useForm();

    const filteredVehicles = useMemo(() => {
        const q = search.trim().toLowerCase();
        if (!q) return vehicles;
        return vehicles.filter(
            (v) =>
                v.apartment.toLowerCase().includes(q) ||
                v.plate.toLowerCase().includes(q) ||
                v.owner.toLowerCase().includes(q)
        );
    }, [vehicles, search]);

    const totalMonthlyFee = useMemo(() => {
        return filteredVehicles
            .filter((v) => v.status === 'ACTIVE')
            .reduce((sum, v) => sum + (VEHICLE_PRICES[v.type]?.price || 0), 0);
    }, [filteredVehicles]);

    const activeCount = useMemo(
        () => filteredVehicles.filter((v) => v.status === 'ACTIVE').length,
        [filteredVehicles]
    );

    const openCreate = () => {
        setEditingVehicle(null);
        form.resetFields();
        form.setFieldsValue({ type: 'MOTORBIKE', registeredAt: dayjs() });
        setModalOpen(true);
    };

    const openEdit = (record) => {
        setEditingVehicle(record);
        form.setFieldsValue({
            ...record,
            registeredAt: record.registeredAt ? dayjs(record.registeredAt) : dayjs(),
        });
        setModalOpen(true);
    };

    const handleSave = (values) => {
        const payload = {
            ...values,
            registeredAt: values.registeredAt.format('YYYY-MM-DD'),
        };
        if (editingVehicle) {
            setVehicles((prev) =>
                prev.map((v) => (v.id === editingVehicle.id ? { ...v, ...payload } : v))
            );
            message.success(`Đã cập nhật thông tin xe ${payload.plate}`);
        } else {
            setVehicles((prev) => [
                { id: String(Date.now()), ...payload, status: 'ACTIVE' },
                ...prev,
            ]);
            message.success(`Đã đăng ký xe ${payload.plate} cho căn ${payload.apartment}`);
        }
        setModalOpen(false);
    };

    const handleCancelVehicle = (id, plate) => {
        setVehicles((prev) =>
            prev.map((v) => (v.id === id ? { ...v, status: 'CANCELLED' } : v))
        );
        message.success(`Đã hủy đăng ký gửi xe ${plate}`);
    };

    const columns = [
        {
            title: 'Căn hộ',
            dataIndex: 'apartment',
            key: 'apartment',
            render: (apt) => <Tag color="blue">{apt}</Tag>,
        },
        {
            title: 'Loại xe',
            dataIndex: 'type',
            key: 'type',
            render: (type) => {
                const info = VEHICLE_PRICES[type];
                return <Tag color={info?.color}>{info?.label || type}</Tag>;
            },
        },
        {
            title: 'Biển số',
            dataIndex: 'plate',
            key: 'plate',
            render: (p) => <Typography.Text strong>{p}</Typography.Text>,
        },
        { title: 'Chủ xe', dataIndex: 'owner', key: 'owner' },
        { title: 'Ngày đăng ký', dataIndex: 'registeredAt', key: 'registeredAt' },
        {
            title: 'Phí / tháng',
            dataIndex: 'type',
            key: 'fee',
            align: 'right',
            render: (type, record) =>
                record.status === 'ACTIVE' ? (
                    formatCurrency(VEHICLE_PRICES[type]?.price || 0)
                ) : (
                    <Typography.Text type="secondary">0 ₫</Typography.Text>
                ),
        },
        {
            title: 'Trạng thái',
            dataIndex: 'status',
            key: 'status',
            render: (s) => (
                <Tag color={s === 'ACTIVE' ? 'green' : 'default'}>
                    {s === 'ACTIVE' ? 'Đang gửi' : 'Đã hủy'}
                </Tag>
            ),
        },
        {
            title: 'Thao tác',
            key: 'actions',
            width: 120,
            render: (_, record) => (
                <Space size="small">
                    <Button
                        type="text"
                        icon={<EditOutlined />}
                        title="Đổi xe / Sửa"
                        onClick={() => openEdit(record)}
                    />
                    {record.status === 'ACTIVE' && (
                        <Popconfirm
                            title={`Hủy đăng ký xe ${record.plate}?`}
                            onConfirm={() => handleCancelVehicle(record.id, record.plate)}
                            okText="Hủy đăng ký"
                            cancelText="Đóng"
                        >
                            <Button type="text" danger icon={<StopOutlined />} title="Hủy đăng ký" />
                        </Popconfirm>
                    )}
                </Space>
            ),
        },
    ];

    return (
        <>
            <PageHeader
                title="Quản lý gửi xe"
                extra={
                    <Button type="primary" icon={<PlusOutlined />} onClick={openCreate}>
                        Đăng ký phương tiện
                    </Button>
                }
            />

            <Row gutter={16} style={{ marginBottom: 16 }}>
                <Col xs={24} sm={8}>
                    <Card size="small">
                        <Statistic
                            title="Xe đang gửi (theo bộ lọc)"
                            value={activeCount}
                            prefix={<CarOutlined />}
                        />
                    </Card>
                </Col>
                <Col xs={24} sm={8}>
                    <Card size="small">
                        <Statistic
                            title="Tổng phí gửi xe / tháng"
                            value={totalMonthlyFee}
                            formatter={(v) => formatCurrency(v)}
                            valueStyle={{ color: '#1677ff' }}
                        />
                    </Card>
                </Col>
                <Col xs={24} sm={8}>
                    <Card size="small">
                        <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                            Đơn giá cấu hình sẵn:
                        </Typography.Text>
                        <div style={{ marginTop: 4 }}>
                            <Tag color="blue">Xe máy: 70.000đ/tháng</Tag>
                            <Tag color="purple">Ô tô: 1.200.000đ/tháng</Tag>
                        </div>
                    </Card>
                </Col>
            </Row>

            <Card>
                <Input
                    placeholder="Tìm theo căn hộ, biển số, chủ xe..."
                    prefix={<SearchOutlined />}
                    allowClear
                    value={search}
                    onChange={(e) => setSearch(e.target.value)}
                    style={{ width: 280, marginBottom: 16 }}
                />

                <Table
                    rowKey="id"
                    loading={loading}
                    dataSource={filteredVehicles}
                    columns={columns}
                    pagination={{ pageSize: 8 }}
                />
            </Card>

            <Modal
                title={editingVehicle ? `Đổi xe / Sửa thông tin (${editingVehicle.plate})` : 'Đăng ký phương tiện mới'}
                open={modalOpen}
                onCancel={() => setModalOpen(false)}
                footer={null}
                destroyOnClose
            >
                <Form form={form} layout="vertical" onFinish={handleSave}>
                    <Form.Item
                        name="apartment"
                        label="Căn hộ"
                        rules={[{ required: true, whitespace: true, message: 'Vui lòng nhập mã căn hộ' }]}
                    >
                        <Input placeholder="VD: A12-04" />
                    </Form.Item>
                    <Form.Item
                        name="type"
                        label="Loại phương tiện"
                        rules={[{ required: true, message: 'Vui lòng chọn loại xe' }]}
                    >
                        <Select
                            options={[
                                { value: 'MOTORBIKE', label: 'Xe máy (70.000đ/tháng)' },
                                { value: 'CAR', label: 'Ô tô (1.200.000đ/tháng)' },
                            ]}
                        />
                    </Form.Item>
                    <Form.Item
                        name="plate"
                        label="Biển số xe"
                        rules={[{ required: true, whitespace: true, message: 'Vui lòng nhập biển số' }]}
                    >
                        <Input placeholder="VD: 30A-456.78" />
                    </Form.Item>
                    <Form.Item
                        name="owner"
                        label="Chủ xe"
                        rules={[{ required: true, whitespace: true, message: 'Vui lòng nhập tên chủ xe' }]}
                    >
                        <Input placeholder="Họ tên chủ xe" />
                    </Form.Item>
                    <Form.Item
                        name="registeredAt"
                        label="Ngày đăng ký"
                        rules={[{ required: true, message: 'Chọn ngày đăng ký' }]}
                    >
                        <DatePicker format="YYYY-MM-DD" style={{ width: '100%' }} />
                    </Form.Item>
                    <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
                        <Button onClick={() => setModalOpen(false)}>Hủy</Button>
                        <Button type="primary" htmlType="submit">
                            {editingVehicle ? 'Lưu thay đổi' : 'Đăng ký'}
                        </Button>
                    </div>
                </Form>
            </Modal>
        </>
    );
}
