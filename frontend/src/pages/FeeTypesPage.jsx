import {
    EditOutlined,
    EyeInvisibleOutlined,
    EyeOutlined,
    PlusOutlined,
    SearchOutlined,
} from '@ant-design/icons';
import {
    Button,
    Card,
    Form,
    Input,
    InputNumber,
    Modal,
    Popconfirm,
    Radio,
    Select,
    Space,
    Switch,
    Table,
    Tag,
    Typography,
    message,
} from 'antd';
import { useEffect, useMemo, useState } from 'react';
import PageHeader from '../components/PageHeader';
import feeTypeApi from '../api/feeTypeApi';
import { getErrorMessage } from '../api/client';

const CALC_METHODS = [
    { value: 'PER_SQM', label: 'Theo m²' },
    { value: 'PER_HOUSEHOLD', label: 'Theo hộ' },
    { value: 'PER_VEHICLE', label: 'Theo xe' },
    { value: 'FREE_AMOUNT', label: 'Số tiền tự do' },
];

const INITIAL_FEE_TYPES = [
    {
        id: 'f1',
        name: 'Phí dịch vụ chung cư',
        description: 'Vệ sinh, bảo vệ, cây xanh, chiếu sáng công cộng (2.500 - 16.500đ/m²)',
        isMandatory: true,
        calcMethod: 'PER_SQM',
        unitPrice: 5000,
        active: true,
        usedInCampaign: true,
    },
    {
        id: 'f2',
        name: 'Phí quản lý vận hành',
        description: 'Chi phí quản lý, vận hành tòa nhà (từ 7.000đ/m²)',
        isMandatory: true,
        calcMethod: 'PER_SQM',
        unitPrice: 7000,
        active: true,
        usedInCampaign: true,
    },
    {
        id: 'f3',
        name: 'Quỹ vì người nghèo',
        description: 'Đóng góp tự nguyện ủng hộ hộ nghèo tại địa phương',
        isMandatory: false,
        calcMethod: 'FREE_AMOUNT',
        unitPrice: 0,
        active: true,
        usedInCampaign: false,
    },
    {
        id: 'f4',
        name: 'Quỹ từ thiện & Khuyến học',
        description: 'Đóng góp tự nguyện hỗ trợ học sinh vượt khó',
        isMandatory: false,
        calcMethod: 'FREE_AMOUNT',
        unitPrice: 0,
        active: true,
        usedInCampaign: false,
    },
    {
        id: 'f5',
        name: 'Phí gửi xe máy',
        description: 'Phí trông giữ xe máy tại hầm B1-B2',
        isMandatory: true,
        calcMethod: 'PER_VEHICLE',
        unitPrice: 70000,
        active: true,
        usedInCampaign: true,
    },
    {
        id: 'f6',
        name: 'Phí gửi ô tô',
        description: 'Phí trông giữ xe ô tô tại hầm B2',
        isMandatory: true,
        calcMethod: 'PER_VEHICLE',
        unitPrice: 1200000,
        active: true,
        usedInCampaign: true,
    },
    {
        id: 'f7',
        name: 'Phí vệ sinh môi trường (cũ)',
        description: 'Đã gộp vào phí dịch vụ chung cư',
        isMandatory: true,
        calcMethod: 'PER_HOUSEHOLD',
        unitPrice: 30000,
        active: false,
        usedInCampaign: true,
    },
];

const mapFeeType = (item) => ({
    id: String(item.id),
    name: item.name ?? '',
    description: item.description ?? '',
    isMandatory: item.isMandatory ?? item.mandatory ?? true,
    calcMethod: item.calcMethod ?? item.calculationMethod ?? 'PER_SQM',
    unitPrice: Number(item.unitPrice ?? item.price ?? 0),
    active: item.active ?? item.isActive ?? true,
    usedInCampaign: item.usedInCampaign ?? false,
});

const formatCurrency = (val) =>
    new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(val);

export default function FeeTypesPage() {
    const [feeTypes, setFeeTypes] = useState([]);
    const [loading, setLoading] = useState(false);

    const fetchFeeTypes = async () => {
        setLoading(true);
        try {
            const data = await feeTypeApi.getAll({ page: 0, size: 100 });
            const list = Array.isArray(data) ? data : data?.content || [];
            setFeeTypes(list.map(mapFeeType));
        } catch (err) {
            message.error(getErrorMessage(err));
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        fetchFeeTypes();
    }, []);
    const [search, setSearch] = useState('');
    const [showHidden, setShowHidden] = useState(true);
    const [modalOpen, setModalOpen] = useState(false);
    const [editingFee, setEditingFee] = useState(null);

    const [form] = Form.useForm();
    const calcMethod = Form.useWatch('calcMethod', form);

    const filteredData = useMemo(() => {
        const q = search.trim().toLowerCase();
        return feeTypes.filter((item) => {
            const matchSearch =
                !q ||
                item.name.toLowerCase().includes(q) ||
                (item.description || '').toLowerCase().includes(q);
            const matchActive = showHidden || item.active;
            return matchSearch && matchActive;
        });
    }, [feeTypes, search, showHidden]);

    const openCreate = () => {
        setEditingFee(null);
        form.resetFields();
        form.setFieldsValue({
            isMandatory: true,
            calcMethod: 'PER_SQM',
            unitPrice: 7000,
        });
        setModalOpen(true);
    };

    const openEdit = (record) => {
        setEditingFee(record);
        form.setFieldsValue({
            name: record.name,
            description: record.description,
            isMandatory: record.isMandatory,
            calcMethod: record.calcMethod,
            unitPrice: record.unitPrice,
        });
        setModalOpen(true);
    };

    const handleSave = async (values) => {
        const payload = {
            ...values,
            unitPrice: values.calcMethod === 'FREE_AMOUNT' ? 0 : values.unitPrice || 0,
        };
        try {
            if (editingFee) {
                await feeTypeApi.update(editingFee.id, payload);
                message.success(`Đã cập nhật khoản thu "${payload.name}"`);
            } else {
                await feeTypeApi.create(payload);
                message.success(`Đã thêm khoản thu "${payload.name}"`);
            }
            setModalOpen(false);
            fetchFeeTypes();
        } catch (err) {
            message.error(getErrorMessage(err));
        }
    };

    const handleToggleActive = (record) => {
        setFeeTypes((prev) =>
            prev.map((item) => (item.id === record.id ? { ...item, active: !item.active } : item))
        );
        message.success(
            record.active
                ? `Đã ẩn / ngừng áp dụng "${record.name}"`
                : `Đã kích hoạt lại "${record.name}"`
        );
    };

    const columns = [
        {
            title: 'Tên khoản thu',
            dataIndex: 'name',
            key: 'name',
            render: (text, record) => (
                <div>
                    <Typography.Text strong style={{ opacity: record.active ? 1 : 0.5 }}>
                        {text}
                    </Typography.Text>
                    {record.description && (
                        <div>
                            <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                                {record.description}
                            </Typography.Text>
                        </div>
                    )}
                </div>
            ),
        },
        {
            title: 'Loại',
            dataIndex: 'isMandatory',
            key: 'isMandatory',
            width: 120,
            render: (val) => (
                <Tag color={val ? 'blue' : 'cyan'}>{val ? 'Bắt buộc' : 'Tự nguyện'}</Tag>
            ),
        },
        {
            title: 'Cách tính',
            dataIndex: 'calcMethod',
            key: 'calcMethod',
            width: 140,
            render: (val) => CALC_METHODS.find((m) => m.value === val)?.label || val,
        },
        {
            title: 'Đơn giá',
            dataIndex: 'unitPrice',
            key: 'unitPrice',
            width: 150,
            align: 'right',
            render: (val, record) =>
                record.calcMethod === 'FREE_AMOUNT' ? (
                    <Typography.Text type="secondary">Tùy tâm</Typography.Text>
                ) : (
                    <Typography.Text strong>{formatCurrency(val)}</Typography.Text>
                ),
        },
        {
            title: 'Trạng thái',
            dataIndex: 'active',
            key: 'active',
            width: 130,
            render: (active) => (
                <Tag color={active ? 'green' : 'default'}>
                    {active ? 'Đang áp dụng' : 'Đã ẩn'}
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
                        title="Sửa"
                        onClick={() => openEdit(record)}
                    />
                    <Popconfirm
                        title={
                            record.active
                                ? `Ẩn / ngừng áp dụng "${record.name}"?`
                                : `Kích hoạt lại "${record.name}"?`
                        }
                        description={
                            record.active && record.usedInCampaign
                                ? 'Khoản thu này đã từng dùng trong đợt thu nên sẽ được ẩn thay vì xóa cứng.'
                                : undefined
                        }
                        onConfirm={() => handleToggleActive(record)}
                        okText="Xác nhận"
                        cancelText="Hủy"
                    >
                        <Button
                            type="text"
                            icon={record.active ? <EyeInvisibleOutlined /> : <EyeOutlined />}
                            title={record.active ? 'Ẩn khoản thu' : 'Hiện lại'}
                        />
                    </Popconfirm>
                </Space>
            ),
        },
    ];

    return (
        <>
            <PageHeader
                title="Danh mục khoản thu"
                extra={
                    <Button type="primary" icon={<PlusOutlined />} onClick={openCreate}>
                        Thêm khoản thu
                    </Button>
                }
            />

            <Card>
                <Space
                    style={{ marginBottom: 16, width: '100%', justifyContent: 'space-between' }}
                    wrap
                >
                    <Input
                        placeholder="Tìm theo tên hoặc mô tả..."
                        prefix={<SearchOutlined />}
                        allowClear
                        value={search}
                        onChange={(e) => setSearch(e.target.value)}
                        style={{ width: 260 }}
                    />
                    <Space>
                        <Typography.Text type="secondary">Hiển thị khoản thu đã ẩn</Typography.Text>
                        <Switch checked={showHidden} onChange={setShowHidden} />
                    </Space>
                </Space>

                <Table
                    rowKey="id"
                    loading={loading}
                    dataSource={filteredData}
                    columns={columns}
                    pagination={{ pageSize: 8 }}
                />
            </Card>

            <Modal
                title={editingFee ? `Sửa khoản thu: ${editingFee.name}` : 'Thêm khoản thu mới'}
                open={modalOpen}
                onCancel={() => setModalOpen(false)}
                footer={null}
                destroyOnClose
            >
                <Form form={form} layout="vertical" onFinish={handleSave}>
                    <Form.Item
                        name="name"
                        label="Tên khoản thu"
                        rules={[{ required: true, whitespace: true, message: 'Vui lòng nhập tên khoản thu' }]}
                    >
                        <Input placeholder="VD: Phí quản lý vận hành" />
                    </Form.Item>
                    <Form.Item name="description" label="Mô tả">
                        <Input.TextArea rows={2} placeholder="Mô tả chi tiết khoản thu..." />
                    </Form.Item>
                    <Form.Item name="isMandatory" label="Tính chất">
                        <Radio.Group>
                            <Radio value={true}>Bắt buộc</Radio>
                            <Radio value={false}>Tự nguyện</Radio>
                        </Radio.Group>
                    </Form.Item>
                    <Form.Item
                        name="calcMethod"
                        label="Cách tính"
                        rules={[{ required: true, message: 'Vui lòng chọn cách tính' }]}
                    >
                        <Select options={CALC_METHODS} />
                    </Form.Item>
                    {calcMethod !== 'FREE_AMOUNT' && (
                        <Form.Item
                            name="unitPrice"
                            label="Đơn giá (VNĐ)"
                            rules={[{ required: true, message: 'Vui lòng nhập đơn giá' }]}
                        >
                            <InputNumber
                                min={0}
                                step={500}
                                style={{ width: '100%' }}
                                formatter={(value) => `${value}`.replace(/\B(?=(\d{3})+(?!\d))/g, ',')}
                                parser={(value) => value?.replace(/\$\s?|(,*)/g, '')}
                            />
                        </Form.Item>
                    )}
                    <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
                        <Button onClick={() => setModalOpen(false)}>Hủy</Button>
                        <Button type="primary" htmlType="submit">
                            {editingFee ? 'Lưu thay đổi' : 'Thêm khoản thu'}
                        </Button>
                    </div>
                </Form>
            </Modal>
        </>
    );
}
