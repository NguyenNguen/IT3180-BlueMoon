import {
    CheckCircleOutlined,
    PlusOutlined,
    SwapOutlined,
    UploadOutlined,
} from '@ant-design/icons';
import {
    Button,
    Card,
    Col,
    DatePicker,
    Form,
    Input,
    InputNumber,
    Modal,
    Row,
    Select,
    Space,
    Statistic,
    Table,
    Tabs,
    Tag,
    Typography,
    Upload,
    message,
} from 'antd';
import dayjs from 'dayjs';
import { useEffect, useMemo, useState } from 'react';
import PageHeader from '../components/PageHeader';
import utilityBillApi from '../api/utilityBillApi';
import { getErrorMessage } from '../api/client';

const formatCurrency = (val) =>
    new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(val);

const STATUS_MAP = {
    UNPAID: { label: 'Chưa thu', color: 'red' },
    COLLECTED: { label: 'Đã thu', color: 'blue' },
    TRANSFERRED: { label: 'Đã chuyển công ty', color: 'green' },
};

const INITIAL_BILLS = [
    {
        id: 'u1',
        type: 'ELECTRIC',
        apartment: 'A12-04',
        month: '2026-12',
        oldIndex: 1240,
        newIndex: 1420,
        amount: 540000,
        status: 'COLLECTED',
    },
    {
        id: 'u2',
        type: 'ELECTRIC',
        apartment: 'B05-09',
        month: '2026-12',
        oldIndex: 890,
        newIndex: 1010,
        amount: 360000,
        status: 'UNPAID',
    },
    {
        id: 'u3',
        type: 'WATER',
        apartment: 'A12-04',
        month: '2026-12',
        oldIndex: 310,
        newIndex: 328,
        amount: 180000,
        status: 'TRANSFERRED',
    },
    {
        id: 'u4',
        type: 'INTERNET',
        apartment: 'A12-04',
        month: '2026-12',
        oldIndex: 0,
        newIndex: 0,
        amount: 250000,
        status: 'COLLECTED',
    },
    {
        id: 'u5',
        type: 'ELECTRIC',
        apartment: 'A03-01',
        month: '2026-12',
        oldIndex: 510,
        newIndex: 645,
        amount: 405000,
        status: 'TRANSFERRED',
    },
    {
        id: 'u6',
        type: 'WATER',
        apartment: 'B05-09',
        month: '2026-12',
        oldIndex: 120,
        newIndex: 132,
        amount: 120000,
        status: 'UNPAID',
    },
    {
        id: 'u7',
        type: 'INTERNET',
        apartment: 'B09-05',
        month: '2026-12',
        oldIndex: 0,
        newIndex: 0,
        amount: 320000,
        status: 'UNPAID',
    },
];

const mapBill = (b) => ({
    id: String(b.id),
    type: b.type ?? b.utilityType ?? 'ELECTRIC',
    apartment: b.apartmentCode ?? b.apartment_code ?? b.apartment ?? '',
    month: b.month ?? b.billingMonth ?? '',
    oldIndex: Number(b.oldIndex ?? 0),
    newIndex: Number(b.newIndex ?? 0),
    amount: Number(b.amount ?? b.totalAmount ?? 0),
    status: b.status ?? 'UNPAID',
});

export default function UtilityBillsPage() {
    const [activeTab, setActiveTab] = useState('ELECTRIC');
    const [monthFilter, setMonthFilter] = useState(dayjs('2026-12'));
    const [bills, setBills] = useState([]);
    const [loading, setLoading] = useState(false);

    useEffect(() => {
        setLoading(true);
        utilityBillApi
            .getAll({ page: 0, size: 100 })
            .then((data) => {
                const list = Array.isArray(data) ? data : data?.content || [];
                setBills(list.map(mapBill));
            })
            .catch((err) => message.error(getErrorMessage(err)))
            .finally(() => setLoading(false));
    }, []);
    const [modalOpen, setModalOpen] = useState(false);

    const [form] = Form.useForm();

    const filteredBills = useMemo(() => {
        const m = monthFilter ? monthFilter.format('YYYY-MM') : null;
        return bills.filter((b) => b.type === activeTab && (!m || b.month === m));
    }, [bills, activeTab, monthFilter]);

    const reconciliation = useMemo(() => {
        const totalSupplier = filteredBills.reduce((s, b) => s + b.amount, 0);
        const totalCollected = filteredBills
            .filter((b) => b.status === 'COLLECTED' || b.status === 'TRANSFERRED')
            .reduce((s, b) => s + b.amount, 0);
        const totalTransferred = filteredBills
            .filter((b) => b.status === 'TRANSFERRED')
            .reduce((s, b) => s + b.amount, 0);
        return { totalSupplier, totalCollected, totalTransferred };
    }, [filteredBills]);

    const handleAddBill = (values) => {
        const newBill = {
            id: String(Date.now()),
            type: activeTab,
            apartment: values.apartment.trim(),
            month: values.month.format('YYYY-MM'),
            oldIndex: values.oldIndex || 0,
            newIndex: values.newIndex || 0,
            amount: values.amount,
            status: 'UNPAID',
        };
        setBills((prev) => [newBill, ...prev]);
        message.success(`Đã thêm hóa đơn cho căn ${newBill.apartment}`);
        form.resetFields();
        setModalOpen(false);
    };

    const handleChangeStatus = (id, nextStatus) => {
        setBills((prev) => prev.map((b) => (b.id === id ? { ...b, status: nextStatus } : b)));
        message.success(`Đã cập nhật trạng thái: ${STATUS_MAP[nextStatus].label}`);
    };

    const handleImportExcel = (file) => {
        message.success(`Đã import dữ liệu từ file "${file.name}" (mô phỏng)`);
        return false;
    };

    const columns = [
        {
            title: 'Căn hộ',
            dataIndex: 'apartment',
            key: 'apartment',
            render: (apt) => <Tag color="blue">{apt}</Tag>,
        },
        { title: 'Tháng', dataIndex: 'month', key: 'month' },
        ...(activeTab !== 'INTERNET'
            ? [
                  { title: 'Chỉ số cũ', dataIndex: 'oldIndex', key: 'oldIndex', align: 'right' },
                  { title: 'Chỉ số mới', dataIndex: 'newIndex', key: 'newIndex', align: 'right' },
              ]
            : []),
        {
            title: 'Số tiền',
            dataIndex: 'amount',
            key: 'amount',
            align: 'right',
            render: (v) => <Typography.Text strong>{formatCurrency(v)}</Typography.Text>,
        },
        {
            title: 'Trạng thái',
            dataIndex: 'status',
            key: 'status',
            render: (s) => <Tag color={STATUS_MAP[s]?.color}>{STATUS_MAP[s]?.label}</Tag>,
        },
        {
            title: 'Cập nhật trạng thái',
            key: 'actions',
            width: 220,
            render: (_, record) => (
                <Space size="small">
                    {record.status === 'UNPAID' && (
                        <Button
                            size="small"
                            type="primary"
                            icon={<CheckCircleOutlined />}
                            onClick={() => handleChangeStatus(record.id, 'COLLECTED')}
                        >
                            Đã thu
                        </Button>
                    )}
                    {record.status === 'COLLECTED' && (
                        <Button
                            size="small"
                            icon={<SwapOutlined />}
                            onClick={() => handleChangeStatus(record.id, 'TRANSFERRED')}
                        >
                            Chuyển công ty
                        </Button>
                    )}
                </Space>
            ),
        },
    ];

    return (
        <>
            <PageHeader
                title="Thu hộ Điện, Nước, Internet"
                extra={
                    <Space wrap>
                        <Upload accept=".xlsx,.xls,.csv" showUploadList={false} beforeUpload={handleImportExcel}>
                            <Button icon={<UploadOutlined />}>Import Excel</Button>
                        </Upload>
                        <Button
                            type="primary"
                            icon={<PlusOutlined />}
                            onClick={() => {
                                form.resetFields();
                                form.setFieldsValue({ month: monthFilter || dayjs() });
                                setModalOpen(true);
                            }}
                        >
                            Nhập hóa đơn
                        </Button>
                    </Space>
                }
            />

            <Row gutter={16} style={{ marginBottom: 16 }}>
                <Col xs={24} sm={8}>
                    <Card size="small">
                        <Statistic
                            title="Tổng phải nộp nhà cung cấp"
                            value={reconciliation.totalSupplier}
                            formatter={(v) => formatCurrency(v)}
                        />
                    </Card>
                </Col>
                <Col xs={24} sm={8}>
                    <Card size="small">
                        <Statistic
                            title="Tổng đã thu hộ trong tháng"
                            value={reconciliation.totalCollected}
                            formatter={(v) => formatCurrency(v)}
                            valueStyle={{ color: '#1677ff' }}
                        />
                    </Card>
                </Col>
                <Col xs={24} sm={8}>
                    <Card size="small">
                        <Statistic
                            title="Đã chuyển cho công ty"
                            value={reconciliation.totalTransferred}
                            formatter={(v) => formatCurrency(v)}
                            valueStyle={{ color: '#3f8600' }}
                        />
                    </Card>
                </Col>
            </Row>

            <Card>
                <Space style={{ marginBottom: 12, justifyContent: 'space-between', width: '100%' }} wrap>
                    <Tabs
                        activeKey={activeTab}
                        onChange={setActiveTab}
                        items={[
                            { key: 'ELECTRIC', label: 'Điện' },
                            { key: 'WATER', label: 'Nước' },
                            { key: 'INTERNET', label: 'Internet' },
                        ]}
                        style={{ marginBottom: 0 }}
                    />
                    <DatePicker
                        picker="month"
                        value={monthFilter}
                        onChange={setMonthFilter}
                        format="MM/YYYY"
                        allowClear
                        placeholder="Chọn tháng"
                    />
                </Space>

                <Table
                    rowKey="id"
                    loading={loading}
                    dataSource={filteredBills}
                    columns={columns}
                    pagination={{ pageSize: 8 }}
                />
            </Card>

            <Modal
                title={`Nhập hóa đơn ${
                    activeTab === 'ELECTRIC' ? 'Điện' : activeTab === 'WATER' ? 'Nước' : 'Internet'
                }`}
                open={modalOpen}
                onCancel={() => setModalOpen(false)}
                footer={null}
                destroyOnClose
            >
                <Form form={form} layout="vertical" onFinish={handleAddBill}>
                    <Space style={{ width: '100%' }} size={12}>
                        <Form.Item
                            name="apartment"
                            label="Căn hộ"
                            rules={[{ required: true, whitespace: true, message: 'Nhập mã căn' }]}
                            style={{ flex: 1 }}
                        >
                            <Input placeholder="VD: A12-04" />
                        </Form.Item>
                        <Form.Item
                            name="month"
                            label="Tháng"
                            rules={[{ required: true, message: 'Chọn tháng' }]}
                            style={{ flex: 1 }}
                        >
                            <DatePicker picker="month" format="MM/YYYY" style={{ width: '100%' }} />
                        </Form.Item>
                    </Space>
                    {activeTab !== 'INTERNET' && (
                        <Space style={{ width: '100%' }} size={12}>
                            <Form.Item name="oldIndex" label="Chỉ số cũ" style={{ flex: 1 }}>
                                <InputNumber min={0} style={{ width: '100%' }} />
                            </Form.Item>
                            <Form.Item name="newIndex" label="Chỉ số mới" style={{ flex: 1 }}>
                                <InputNumber min={0} style={{ width: '100%' }} />
                            </Form.Item>
                        </Space>
                    )}
                    <Form.Item
                        name="amount"
                        label="Số tiền theo thông báo (VNĐ)"
                        rules={[{ required: true, message: 'Vui lòng nhập số tiền' }]}
                    >
                        <InputNumber
                            min={0}
                            step={10000}
                            style={{ width: '100%' }}
                            formatter={(v) => `${v}`.replace(/\B(?=(\d{3})+(?!\d))/g, ',')}
                            parser={(v) => v?.replace(/\$\s?|(,*)/g, '')}
                        />
                    </Form.Item>
                    <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
                        <Button onClick={() => setModalOpen(false)}>Hủy</Button>
                        <Button type="primary" htmlType="submit">
                            Lưu hóa đơn
                        </Button>
                    </div>
                </Form>
            </Modal>
        </>
    );
}
