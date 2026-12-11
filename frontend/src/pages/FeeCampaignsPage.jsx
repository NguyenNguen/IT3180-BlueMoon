import {
    CalendarOutlined,
    CheckCircleOutlined,
    EditOutlined,
    EyeOutlined,
    LockOutlined,
    PlusOutlined,
    PrinterOutlined,
} from '@ant-design/icons';
import {
    Button,
    Card,
    Col,
    DatePicker,
    Drawer,
    Form,
    Input,
    Modal,
    Popconfirm,
    Radio,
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
import feeCampaignApi from '../api/feeCampaignApi';
import { getErrorMessage } from '../api/client';

const formatCurrency = (val) =>
    new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(val);

const FEE_TYPES = [
    { id: 'f1', name: 'Phí dịch vụ chung cư', calcMethod: 'PER_SQM', unitPrice: 5000 },
    { id: 'f2', name: 'Phí quản lý vận hành', calcMethod: 'PER_SQM', unitPrice: 7000 },
    { id: 'f3', name: 'Phí gửi xe tháng', calcMethod: 'PER_VEHICLE', unitPrice: 100000 },
    { id: 'f4', name: 'Quỹ vì người nghèo', calcMethod: 'FREE_AMOUNT', unitPrice: 0 },
];

const APARTMENTS = [
    { code: 'A12-04', owner: 'Nguyễn Văn Hùng', area: 78.5, vehicles: 2 },
    { code: 'B05-09', owner: 'Trần Thị Mai', area: 64.0, vehicles: 1 },
    { code: 'A08-02', owner: 'Lê Hoàng Nam', area: 92.0, vehicles: 2 },
    { code: 'C11-06', owner: 'Phạm Minh Tuấn', area: 55.5, vehicles: 1 },
];

const INITIAL_CAMPAIGNS = [
    {
        id: 'cp1',
        name: 'Phí quản lý tháng 12/2026',
        feeTypeName: 'Phí quản lý vận hành',
        period: '2026-12',
        deadline: '2026-12-20',
        status: 'OPEN',
        items: [
            { key: '1', apartment: 'A12-04', owner: 'Nguyễn Văn Hùng', amountDue: 549500, amountPaid: 549500, paid: true },
            { key: '2', apartment: 'B05-09', owner: 'Trần Thị Mai', amountDue: 448000, amountPaid: 448000, paid: true },
            { key: '3', apartment: 'A08-02', owner: 'Lê Hoàng Nam', amountDue: 644000, amountPaid: 0, paid: false },
            { key: '4', apartment: 'C11-06', owner: 'Phạm Minh Tuấn', amountDue: 388500, amountPaid: 0, paid: false },
        ],
    },
    {
        id: 'cp2',
        name: 'Phí dịch vụ tháng 11/2026',
        feeTypeName: 'Phí dịch vụ chung cư',
        period: '2026-11',
        deadline: '2026-11-25',
        status: 'CLOSED',
        items: [
            { key: '1', apartment: 'A12-04', owner: 'Nguyễn Văn Hùng', amountDue: 392500, amountPaid: 392500, paid: true },
            { key: '2', apartment: 'B05-09', owner: 'Trần Thị Mai', amountDue: 320000, amountPaid: 320000, paid: true },
        ],
    },
];

const mapCampaign = (c) => ({
    id: String(c.id),
    name: c.name ?? '',
    feeTypeName: c.feeTypeName ?? c.feeType?.name ?? '',
    period: c.period ?? '',
    deadline: c.deadline ?? c.dueDate ?? '',
    status: c.status ?? 'OPEN',
    items: c.items || [],
});

export default function FeeCampaignsPage() {
    const [campaigns, setCampaigns] = useState([]);
    const [loading, setLoading] = useState(false);

    const fetchCampaigns = async () => {
        setLoading(true);
        try {
            const data = await feeCampaignApi.getAll({ page: 0, size: 100 });
            const list = Array.isArray(data) ? data : data?.content || [];
            setCampaigns(list.map(mapCampaign));
        } catch (err) {
            message.error(getErrorMessage(err));
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        fetchCampaigns();
    }, []);
    const [monthFilter, setMonthFilter] = useState(null);
    const [statusFilter, setStatusFilter] = useState(undefined);

    const [createOpen, setCreateOpen] = useState(false);
    const [detailCampaign, setDetailCampaign] = useState(null);
    const [editDeadlineCampaign, setEditDeadlineCampaign] = useState(null);

    const [createForm] = Form.useForm();
    const [deadlineForm] = Form.useForm();
    const scope = Form.useWatch('scope', createForm);

    const filteredCampaigns = useMemo(() => {
        return campaigns.filter((c) => {
            const matchMonth = !monthFilter || c.period === monthFilter.format('YYYY-MM');
            const matchStatus = !statusFilter || c.status === statusFilter;
            return matchMonth && matchStatus;
        });
    }, [campaigns, monthFilter, statusFilter]);

    const handleCreateCampaign = (values) => {
        const fee = FEE_TYPES.find((f) => f.id === values.feeTypeId);
        const targetApartments =
            values.scope === 'SELECTED'
                ? APARTMENTS.filter((a) => (values.apartments || []).includes(a.code))
                : APARTMENTS;

        const generatedItems = targetApartments.map((apt, idx) => {
            let amountDue = 0;
            if (fee.calcMethod === 'PER_SQM') amountDue = Math.round(fee.unitPrice * apt.area);
            else if (fee.calcMethod === 'PER_VEHICLE') amountDue = fee.unitPrice * apt.vehicles;
            return {
                key: String(idx + 1),
                apartment: apt.code,
                owner: apt.owner,
                amountDue,
                amountPaid: 0,
                paid: false,
            };
        });

        const periodStr = values.period.format('YYYY-MM');
        const newCampaign = {
            id: String(Date.now()),
            name: values.name?.trim() || `${fee.name} (${values.period.format('MM/YYYY')})`,
            feeTypeName: fee.name,
            period: periodStr,
            deadline: values.deadline.format('YYYY-MM-DD'),
            status: 'OPEN',
            items: generatedItems,
        };

        setCampaigns((prev) => [newCampaign, ...prev]);
        message.success(`Đã tạo đợt thu và sinh danh sách phải nộp cho ${generatedItems.length} hộ`);
        createForm.resetFields();
        setCreateOpen(false);
    };

    const handleCloseCampaign = (id) => {
        setCampaigns((prev) =>
            prev.map((c) => (c.id === id ? { ...c, status: 'CLOSED' } : c))
        );
        message.success('Đã đóng đợt thu');
    };

    const handleSaveDeadline = (values) => {
        const newDate = values.deadline.format('YYYY-MM-DD');
        setCampaigns((prev) =>
            prev.map((c) => (c.id === editDeadlineCampaign.id ? { ...c, deadline: newDate } : c))
        );
        message.success(`Đã cập nhật hạn nộp thành ${newDate}`);
        setEditDeadlineCampaign(null);
    };

    const handlePrintNotice = (campaign) => {
        const unpaid = campaign.items.filter((i) => !i.paid);
        message.success(
            `Đã xuất thông báo thu tiền "${campaign.name}" cho ${unpaid.length} hộ chưa nộp`
        );
    };

    const columns = [
        {
            title: 'Tên đợt thu',
            dataIndex: 'name',
            key: 'name',
            render: (text, record) => (
                <div>
                    <Typography.Text strong>{text}</Typography.Text>
                    <div>
                        <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                            Khoản thu: {record.feeTypeName}
                        </Typography.Text>
                    </div>
                </div>
            ),
        },
        {
            title: 'Kỳ thu',
            dataIndex: 'period',
            key: 'period',
            render: (p) => dayjs(p).format('MM/YYYY'),
        },
        {
            title: 'Thời hạn',
            dataIndex: 'deadline',
            key: 'deadline',
            render: (d) => <Tag icon={<CalendarOutlined />}>{d}</Tag>,
        },
        {
            title: 'Tiến độ',
            key: 'progress',
            render: (_, record) => {
                const paidCount = record.items.filter((i) => i.paid).length;
                return `${paidCount}/${record.items.length} hộ`;
            },
        },
        {
            title: 'Trạng thái',
            dataIndex: 'status',
            key: 'status',
            render: (s) => (
                <Tag color={s === 'OPEN' ? 'green' : 'default'}>
                    {s === 'OPEN' ? 'Đang thu' : 'Đã đóng'}
                </Tag>
            ),
        },
        {
            title: 'Thao tác',
            key: 'actions',
            width: 180,
            render: (_, record) => (
                <Space size="small">
                    <Button
                        type="text"
                        icon={<EyeOutlined />}
                        title="Chi tiết đợt thu"
                        onClick={() => setDetailCampaign(record)}
                    />
                    {record.status === 'OPEN' && (
                        <>
                            <Button
                                type="text"
                                icon={<EditOutlined />}
                                title="Sửa thời hạn"
                                onClick={() => {
                                    setEditDeadlineCampaign(record);
                                    deadlineForm.setFieldsValue({ deadline: dayjs(record.deadline) });
                                }}
                            />
                            <Popconfirm
                                title="Đóng đợt thu này?"
                                onConfirm={() => handleCloseCampaign(record.id)}
                                okText="Đóng"
                                cancelText="Hủy"
                            >
                                <Button type="text" danger icon={<LockOutlined />} title="Đóng đợt thu" />
                            </Popconfirm>
                        </>
                    )}
                </Space>
            ),
        },
    ];

    const detailStats = useMemo(() => {
        if (!detailCampaign) return { totalDue: 0, totalPaid: 0, remaining: 0 };
        const totalDue = detailCampaign.items.reduce((sum, i) => sum + i.amountDue, 0);
        const totalPaid = detailCampaign.items.reduce((sum, i) => sum + i.amountPaid, 0);
        return { totalDue, totalPaid, remaining: Math.max(totalDue - totalPaid, 0) };
    }, [detailCampaign]);

    return (
        <>
            <PageHeader
                title="Quản lý đợt thu"
                extra={
                    <Button
                        type="primary"
                        icon={<PlusOutlined />}
                        onClick={() => {
                            createForm.resetFields();
                            createForm.setFieldsValue({
                                scope: 'ALL',
                                period: dayjs(),
                                deadline: dayjs().add(15, 'day'),
                            });
                            setCreateOpen(true);
                        }}
                    >
                        Tạo đợt thu
                    </Button>
                }
            />

            <Card>
                <Space wrap style={{ marginBottom: 16 }}>
                    <DatePicker
                        picker="month"
                        placeholder="Lọc theo tháng"
                        value={monthFilter}
                        onChange={setMonthFilter}
                        format="MM/YYYY"
                        allowClear
                    />
                    <Select
                        placeholder="Trạng thái"
                        allowClear
                        value={statusFilter}
                        onChange={setStatusFilter}
                        style={{ width: 160 }}
                        options={[
                            { value: 'OPEN', label: 'Đang thu' },
                            { value: 'CLOSED', label: 'Đã đóng' },
                        ]}
                    />
                </Space>

                <Table
                    rowKey="id"
                    loading={loading}
                    dataSource={filteredCampaigns}
                    columns={columns}
                    pagination={{ pageSize: 8 }}
                />
            </Card>

            {/* Modal Tạo đợt thu */}
            <Modal
                title="Tạo đợt thu mới"
                open={createOpen}
                onCancel={() => setCreateOpen(false)}
                footer={null}
                destroyOnClose
            >
                <Form form={createForm} layout="vertical" onFinish={handleCreateCampaign}>
                    <Form.Item
                        name="feeTypeId"
                        label="Khoản thu"
                        rules={[{ required: true, message: 'Vui lòng chọn khoản thu' }]}
                    >
                        <Select
                            placeholder="Chọn khoản thu"
                            options={FEE_TYPES.map((f) => ({
                                value: f.id,
                                label: `${f.name} (${
                                    f.calcMethod === 'FREE_AMOUNT'
                                        ? 'Tự do'
                                        : formatCurrency(f.unitPrice)
                                })`,
                            }))}
                        />
                    </Form.Item>
                    <Form.Item name="name" label="Tên đợt thu (để trống sẽ tự đặt theo kỳ)">
                        <Input placeholder="VD: Phí quản lý tháng 12/2026" />
                    </Form.Item>
                    <Space style={{ width: '100%' }} size={12}>
                        <Form.Item
                            name="period"
                            label="Kỳ thu (Tháng/Năm)"
                            rules={[{ required: true, message: 'Chọn kỳ thu' }]}
                            style={{ flex: 1 }}
                        >
                            <DatePicker picker="month" format="MM/YYYY" style={{ width: '100%' }} />
                        </Form.Item>
                        <Form.Item
                            name="deadline"
                            label="Thời hạn nộp"
                            rules={[{ required: true, message: 'Chọn thời hạn' }]}
                            style={{ flex: 1 }}
                        >
                            <DatePicker format="YYYY-MM-DD" style={{ width: '100%' }} />
                        </Form.Item>
                    </Space>
                    <Form.Item name="scope" label="Phạm vi áp dụng">
                        <Radio.Group>
                            <Radio value="ALL">Tất cả hộ ({APARTMENTS.length} hộ)</Radio>
                            <Radio value="SELECTED">Chọn hộ cụ thể</Radio>
                        </Radio.Group>
                    </Form.Item>
                    {scope === 'SELECTED' && (
                        <Form.Item
                            name="apartments"
                            label="Chọn căn hộ"
                            rules={[{ required: true, message: 'Vui lòng chọn ít nhất 1 căn hộ' }]}
                        >
                            <Select
                                mode="multiple"
                                placeholder="Chọn các căn hộ áp dụng"
                                options={APARTMENTS.map((a) => ({
                                    value: a.code,
                                    label: `${a.code} - ${a.owner} (${a.area} m²)`,
                                }))}
                            />
                        </Form.Item>
                    )}
                    <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
                        <Button onClick={() => setCreateOpen(false)}>Hủy</Button>
                        <Button type="primary" htmlType="submit">
                            Tạo & Sinh danh sách phải nộp
                        </Button>
                    </div>
                </Form>
            </Modal>

            {/* Modal Sửa thời hạn */}
            <Modal
                title={`Sửa thời hạn — ${editDeadlineCampaign?.name || ''}`}
                open={Boolean(editDeadlineCampaign)}
                onCancel={() => setEditDeadlineCampaign(null)}
                footer={null}
                destroyOnClose
            >
                <Form form={deadlineForm} layout="vertical" onFinish={handleSaveDeadline}>
                    <Form.Item
                        name="deadline"
                        label="Thời hạn mới"
                        rules={[{ required: true, message: 'Vui lòng chọn thời hạn mới' }]}
                    >
                        <DatePicker format="YYYY-MM-DD" style={{ width: '100%' }} />
                    </Form.Item>
                    <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
                        <Button onClick={() => setEditDeadlineCampaign(null)}>Hủy</Button>
                        <Button type="primary" htmlType="submit">
                            Lưu thời hạn
                        </Button>
                    </div>
                </Form>
            </Modal>

            {/* Drawer Chi tiết đợt thu */}
            <Drawer
                title={`Chi tiết đợt thu: ${detailCampaign?.name || ''}`}
                open={Boolean(detailCampaign)}
                onClose={() => setDetailCampaign(null)}
                width={680}
                extra={
                    detailCampaign && (
                        <Button
                            type="primary"
                            icon={<PrinterOutlined />}
                            onClick={() => handlePrintNotice(detailCampaign)}
                        >
                            Gửi / In thông báo
                        </Button>
                    )
                }
            >
                {detailCampaign && (
                    <>
                        <Row gutter={16} style={{ marginBottom: 20 }}>
                            <Col span={8}>
                                <Card size="small">
                                    <Statistic
                                        title="Tổng phải thu"
                                        value={detailStats.totalDue}
                                        formatter={(v) => formatCurrency(v)}
                                        valueStyle={{ fontSize: 16 }}
                                    />
                                </Card>
                            </Col>
                            <Col span={8}>
                                <Card size="small">
                                    <Statistic
                                        title="Đã thu"
                                        value={detailStats.totalPaid}
                                        formatter={(v) => formatCurrency(v)}
                                        valueStyle={{ fontSize: 16, color: '#3f8600' }}
                                    />
                                </Card>
                            </Col>
                            <Col span={8}>
                                <Card size="small">
                                    <Statistic
                                        title="Còn thiếu"
                                        value={detailStats.remaining}
                                        formatter={(v) => formatCurrency(v)}
                                        valueStyle={{ fontSize: 16, color: '#cf1322' }}
                                    />
                                </Card>
                            </Col>
                        </Row>

                        <Table
                            size="small"
                            dataSource={detailCampaign.items}
                            pagination={false}
                            columns={[
                                { title: 'Căn hộ', dataIndex: 'apartment', key: 'apartment' },
                                { title: 'Chủ hộ', dataIndex: 'owner', key: 'owner' },
                                {
                                    title: 'Phải nộp',
                                    dataIndex: 'amountDue',
                                    key: 'amountDue',
                                    align: 'right',
                                    render: (v) => formatCurrency(v),
                                },
                                {
                                    title: 'Đã nộp',
                                    dataIndex: 'amountPaid',
                                    key: 'amountPaid',
                                    align: 'right',
                                    render: (v) => formatCurrency(v),
                                },
                                {
                                    title: 'Trạng thái',
                                    dataIndex: 'paid',
                                    key: 'paid',
                                    render: (paid) => (
                                        <Tag
                                            icon={paid ? <CheckCircleOutlined /> : undefined}
                                            color={paid ? 'green' : 'red'}
                                        >
                                            {paid ? 'Đã nộp' : 'Chưa nộp'}
                                        </Tag>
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
