import {
    CheckCircleOutlined,
    DeleteOutlined,
    DollarOutlined,
    PrinterOutlined,
    SearchOutlined,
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
    message,
} from 'antd';
import dayjs from 'dayjs';
import { useEffect, useMemo, useState } from 'react';
import PageHeader from '../components/PageHeader';
import paymentApi from '../api/paymentApi';
import { getErrorMessage } from '../api/client';
import { getCurrentUser } from '../utils/auth';

const formatCurrency = (val) =>
    new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(val);

const CAMPAIGNS = [
    { id: 'cp1', name: 'Đợt thu tháng 12/2026 (Phí quản lý & Dịch vụ)' },
    { id: 'cp2', name: 'Quỹ vì người nghèo 2026 (Tự nguyện)' },
];

const INITIAL_OBLIGATIONS = [
    {
        id: 'ob1',
        campaignId: 'cp1',
        apartment: 'A12-04',
        owner: 'Nguyễn Văn Hùng',
        feeName: 'Phí quản lý vận hành',
        isVoluntary: false,
        amountDue: 549500,
        amountPaid: 300000,
    },
    {
        id: 'ob2',
        campaignId: 'cp1',
        apartment: 'A12-04',
        owner: 'Nguyễn Văn Hùng',
        feeName: 'Phí dịch vụ chung cư',
        isVoluntary: false,
        amountDue: 392500,
        amountPaid: 0,
    },
    {
        id: 'ob3',
        campaignId: 'cp1',
        apartment: 'B05-09',
        owner: 'Trần Thị Mai',
        feeName: 'Phí quản lý vận hành',
        isVoluntary: false,
        amountDue: 448000,
        amountPaid: 448000,
    },
    {
        id: 'ob4',
        campaignId: 'cp2',
        apartment: 'A12-04',
        owner: 'Nguyễn Văn Hùng',
        feeName: 'Quỹ vì người nghèo',
        isVoluntary: true,
        amountDue: 0,
        amountPaid: 0,
    },
];

const INITIAL_TRANSACTIONS = [
    {
        id: 'tx1',
        receiptNo: 'PT-202612-001',
        apartment: 'A12-04',
        owner: 'Nguyễn Văn Hùng',
        feeName: 'Phí quản lý vận hành',
        amount: 300000,
        paidAt: '2026-12-05',
        method: 'Chuyển khoản',
        collector: 'Kế toán Thu',
        note: 'Nộp trước một phần',
        status: 'ACTIVE',
        cancelReason: '',
    },
    {
        id: 'tx2',
        receiptNo: 'PT-202612-002',
        apartment: 'B05-09',
        owner: 'Trần Thị Mai',
        feeName: 'Phí quản lý vận hành',
        amount: 448000,
        paidAt: '2026-12-06',
        method: 'Tiền mặt',
        collector: 'Kế toán Thu',
        note: '',
        status: 'ACTIVE',
        cancelReason: '',
    },
];

const DEBT_LIST = [
    { key: '1', apartment: 'A12-04', owner: 'Nguyễn Văn Hùng', totalDebt: 642000, debtMonths: 1 },
    { key: '2', apartment: 'A08-02', owner: 'Lê Hoàng Nam', totalDebt: 2650000, debtMonths: 3 },
    { key: '3', apartment: 'C11-06', owner: 'Phạm Minh Tuấn', totalDebt: 1450000, debtMonths: 2 },
];

export default function PaymentsPage() {
    const user = getCurrentUser();
    const [selectedCampaign, setSelectedCampaign] = useState('cp1');
    const [apartmentSearch, setApartmentSearch] = useState('');
    const [selectedApartment, setSelectedApartment] = useState('A12-04');

    const [obligations, setObligations] = useState([]);
    const [transactions, setTransactions] = useState([]);
    const [loading, setLoading] = useState(false);

    useEffect(() => {
        setLoading(true);
        paymentApi
            .getAll({ page: 0, size: 100 })
            .then((data) => {
                const list = Array.isArray(data) ? data : data?.content || [];
                setObligations(list);
                setTransactions(list);
            })
            .catch((err) => message.error(getErrorMessage(err)))
            .finally(() => setLoading(false));
    }, []);

    const [payTarget, setPayTarget] = useState(null);
    const [cancelTarget, setCancelTarget] = useState(null);
    const [debtMonthsFilter, setDebtMonthsFilter] = useState(0);

    const [payForm] = Form.useForm();
    const [cancelForm] = Form.useForm();

    const apartmentOptions = useMemo(() => {
        const map = new Map();
        obligations
            .filter((o) => o.campaignId === selectedCampaign)
            .forEach((o) => {
                if (!map.has(o.apartment)) {
                    map.set(o.apartment, { value: o.apartment, label: `${o.apartment} - ${o.owner}` });
                }
            });
        return Array.from(map.values()).filter((opt) =>
            opt.label.toLowerCase().includes(apartmentSearch.trim().toLowerCase())
        );
    }, [obligations, selectedCampaign, apartmentSearch]);

    const currentObligations = useMemo(() => {
        return obligations.filter(
            (o) => o.campaignId === selectedCampaign && o.apartment === selectedApartment
        );
    }, [obligations, selectedCampaign, selectedApartment]);

    const summary = useMemo(() => {
        const due = currentObligations.reduce((s, o) => s + o.amountDue, 0);
        const paid = currentObligations.reduce((s, o) => s + o.amountPaid, 0);
        return { due, paid, remaining: Math.max(due - paid, 0) };
    }, [currentObligations]);

    const openPayModal = (record) => {
        setPayTarget(record);
        const remaining = Math.max(record.amountDue - record.amountPaid, 0);
        payForm.setFieldsValue({
            amount: record.isVoluntary ? undefined : remaining,
            paidAt: dayjs(),
            method: 'Tiền mặt',
            collector: user?.fullName || 'Kế toán',
            note: '',
        });
    };

    const handleRecordPayment = (values) => {
        const amount = Number(values.amount || 0);
        if (amount <= 0) {
            message.warning('Số tiền nộp phải lớn hơn 0 (hoặc bỏ qua nếu hộ không đóng khoản tự nguyện)');
            return;
        }

        setObligations((prev) =>
            prev.map((o) =>
                o.id === payTarget.id ? { ...o, amountPaid: o.amountPaid + amount } : o
            )
        );

        const newTx = {
            id: String(Date.now()),
            receiptNo: `PT-${dayjs().format('YYYYMM')}-${String(transactions.length + 1).padStart(3, '0')}`,
            apartment: payTarget.apartment,
            owner: payTarget.owner,
            feeName: payTarget.feeName,
            amount,
            paidAt: values.paidAt.format('YYYY-MM-DD'),
            method: values.method,
            collector: values.collector,
            note: values.note || '',
            status: 'ACTIVE',
            cancelReason: '',
        };
        setTransactions((prev) => [newTx, ...prev]);
        message.success(`Đã ghi nhận phiếu thu ${newTx.receiptNo}`);
        setPayTarget(null);
    };

    const handlePrintReceipt = (tx) => {
        const content = [
            'PHIẾU THU TIỀN - CHUNG CƯ BLUEMOON',
            `Số phiếu: ${tx.receiptNo}`,
            `Ngày nộp: ${tx.paidAt}`,
            `Căn hộ: ${tx.apartment} - Chủ hộ: ${tx.owner}`,
            `Khoản thu: ${tx.feeName}`,
            `Số tiền: ${formatCurrency(tx.amount)}`,
            `Hình thức: ${tx.method}`,
            `Người thu: ${tx.collector}`,
            `Ghi chú: ${tx.note || '-'}`,
        ].join('\n');

        const blob = new Blob(['\uFEFF' + content], { type: 'text/plain;charset=utf-8;' });
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url;
        link.setAttribute('download', `${tx.receiptNo}.txt`);
        document.body.appendChild(link);
        link.click();
        document.body.removeChild(link);
        URL.revokeObjectURL(url);
        message.success(`Đã xuất phiếu thu ${tx.receiptNo}`);
    };

    const handleCancelReceipt = (values) => {
        setTransactions((prev) =>
            prev.map((tx) =>
                tx.id === cancelTarget.id
                    ? { ...tx, status: 'CANCELLED', cancelReason: values.reason }
                    : tx
            )
        );
        message.success(`Đã hủy phiếu thu ${cancelTarget.receiptNo}`);
        cancelForm.resetFields();
        setCancelTarget(null);
    };

    const filteredDebts = useMemo(() => {
        return DEBT_LIST.filter((d) => d.debtMonths >= debtMonthsFilter);
    }, [debtMonthsFilter]);

    return (
        <>
            <PageHeader title="Thu phí & Công nợ" />

            <Card>
                <Tabs
                    items={[
                        {
                            key: 'collect',
                            label: 'Ghi nhận thu phí',
                            children: (
                                <>
                                    <Space wrap style={{ marginBottom: 16 }}>
                                        <Select
                                            value={selectedCampaign}
                                            onChange={setSelectedCampaign}
                                            style={{ width: 320 }}
                                            options={CAMPAIGNS.map((c) => ({ value: c.id, label: c.name }))}
                                        />
                                        <Input
                                            placeholder="Tìm số căn hoặc tên chủ hộ..."
                                            prefix={<SearchOutlined />}
                                            allowClear
                                            value={apartmentSearch}
                                            onChange={(e) => setApartmentSearch(e.target.value)}
                                            style={{ width: 220 }}
                                        />
                                        <Select
                                            value={selectedApartment}
                                            onChange={setSelectedApartment}
                                            style={{ width: 240 }}
                                            options={apartmentOptions}
                                            placeholder="Chọn căn hộ"
                                        />
                                    </Space>

                                    <Row gutter={16} style={{ marginBottom: 16 }}>
                                        <Col xs={24} sm={8}>
                                            <Card size="small">
                                                <Statistic
                                                    title="Tổng phải nộp"
                                                    value={summary.due}
                                                    formatter={(v) => formatCurrency(v)}
                                                />
                                            </Card>
                                        </Col>
                                        <Col xs={24} sm={8}>
                                            <Card size="small">
                                                <Statistic
                                                    title="Đã nộp"
                                                    value={summary.paid}
                                                    formatter={(v) => formatCurrency(v)}
                                                    valueStyle={{ color: '#3f8600' }}
                                                />
                                            </Card>
                                        </Col>
                                        <Col xs={24} sm={8}>
                                            <Card size="small">
                                                <Statistic
                                                    title="Còn nợ"
                                                    value={summary.remaining}
                                                    formatter={(v) => formatCurrency(v)}
                                                    valueStyle={{ color: '#cf1322' }}
                                                />
                                            </Card>
                                        </Col>
                                    </Row>

                                    <Table
                                        rowKey="id"
                                        dataSource={currentObligations}
                                        pagination={false}
                                        columns={[
                                            {
                                                title: 'Khoản thu',
                                                dataIndex: 'feeName',
                                                key: 'feeName',
                                                render: (text, r) => (
                                                    <Space>
                                                        <span>{text}</span>
                                                        {r.isVoluntary && <Tag color="cyan">Tự nguyện</Tag>}
                                                    </Space>
                                                ),
                                            },
                                            {
                                                title: 'Phải nộp',
                                                dataIndex: 'amountDue',
                                                key: 'amountDue',
                                                align: 'right',
                                                render: (v, r) => (r.isVoluntary ? 'Tùy tâm' : formatCurrency(v)),
                                            },
                                            {
                                                title: 'Đã nộp',
                                                dataIndex: 'amountPaid',
                                                key: 'amountPaid',
                                                align: 'right',
                                                render: (v) => formatCurrency(v),
                                            },
                                            {
                                                title: 'Còn nợ',
                                                key: 'remaining',
                                                align: 'right',
                                                render: (_, r) => {
                                                    if (r.isVoluntary) return '-';
                                                    const rem = Math.max(r.amountDue - r.amountPaid, 0);
                                                    return (
                                                        <Typography.Text type={rem > 0 ? 'danger' : 'success'}>
                                                            {formatCurrency(rem)}
                                                        </Typography.Text>
                                                    );
                                                },
                                            },
                                            {
                                                title: 'Thao tác',
                                                key: 'action',
                                                width: 150,
                                                render: (_, r) => {
                                                    const done = !r.isVoluntary && r.amountPaid >= r.amountDue;
                                                    return done ? (
                                                        <Tag icon={<CheckCircleOutlined />} color="green">
                                                            Đã đủ
                                                        </Tag>
                                                    ) : (
                                                        <Button
                                                            type="primary"
                                                            size="small"
                                                            icon={<DollarOutlined />}
                                                            onClick={() => openPayModal(r)}
                                                        >
                                                            Ghi nhận thu
                                                        </Button>
                                                    );
                                                },
                                            },
                                        ]}
                                    />
                                </>
                            ),
                        },
                        {
                            key: 'history',
                            label: `Lịch sử giao dịch (${transactions.length})`,
                            children: (
                                <Table
                                    rowKey="id"
                                    dataSource={transactions}
                                    pagination={{ pageSize: 8 }}
                                    columns={[
                                        { title: 'Số phiếu', dataIndex: 'receiptNo', key: 'receiptNo' },
                                        { title: 'Căn hộ', dataIndex: 'apartment', key: 'apartment' },
                                        { title: 'Khoản thu', dataIndex: 'feeName', key: 'feeName' },
                                        {
                                            title: 'Số tiền',
                                            dataIndex: 'amount',
                                            key: 'amount',
                                            align: 'right',
                                            render: (v) => formatCurrency(v),
                                        },
                                        { title: 'Ngày nộp', dataIndex: 'paidAt', key: 'paidAt' },
                                        { title: 'Hình thức', dataIndex: 'method', key: 'method' },
                                        {
                                            title: 'Trạng thái',
                                            dataIndex: 'status',
                                            key: 'status',
                                            render: (s, r) =>
                                                s === 'ACTIVE' ? (
                                                    <Tag color="green">Hợp lệ</Tag>
                                                ) : (
                                                    <Tag color="red" title={r.cancelReason}>
                                                        Đã hủy
                                                    </Tag>
                                                ),
                                        },
                                        {
                                            title: 'Thao tác',
                                            key: 'actions',
                                            render: (_, r) => (
                                                <Space size="small">
                                                    <Button
                                                        type="text"
                                                        icon={<PrinterOutlined />}
                                                        title="In phiếu thu"
                                                        onClick={() => handlePrintReceipt(r)}
                                                    />
                                                    {r.status === 'ACTIVE' && (
                                                        <Button
                                                            type="text"
                                                            danger
                                                            icon={<DeleteOutlined />}
                                                            title="Hủy phiếu"
                                                            onClick={() => setCancelTarget(r)}
                                                        />
                                                    )}
                                                </Space>
                                            ),
                                        },
                                    ]}
                                />
                            ),
                        },
                        {
                            key: 'debt',
                            label: `Công nợ (${filteredDebts.length})`,
                            children: (
                                <>
                                    <Space style={{ marginBottom: 16 }}>
                                        <Typography.Text>Lọc theo số tháng nợ:</Typography.Text>
                                        <Select
                                            value={debtMonthsFilter}
                                            onChange={setDebtMonthsFilter}
                                            style={{ width: 160 }}
                                            options={[
                                                { value: 0, label: 'Tất cả hộ nợ' },
                                                { value: 1, label: 'Từ 1 tháng trở lên' },
                                                { value: 2, label: 'Từ 2 tháng trở lên' },
                                                { value: 3, label: 'Từ 3 tháng trở lên' },
                                            ]}
                                        />
                                    </Space>
                                    <Table
                                        dataSource={filteredDebts}
                                        pagination={false}
                                        columns={[
                                            { title: 'Căn hộ', dataIndex: 'apartment', key: 'apartment' },
                                            { title: 'Chủ hộ', dataIndex: 'owner', key: 'owner' },
                                            {
                                                title: 'Tổng tiền nợ',
                                                dataIndex: 'totalDebt',
                                                key: 'totalDebt',
                                                align: 'right',
                                                render: (v) => (
                                                    <Typography.Text type="danger">
                                                        {formatCurrency(v)}
                                                    </Typography.Text>
                                                ),
                                            },
                                            {
                                                title: 'Số tháng nợ',
                                                dataIndex: 'debtMonths',
                                                key: 'debtMonths',
                                                render: (m) => (
                                                    <Tag color={m >= 3 ? 'red' : 'orange'}>{m} tháng</Tag>
                                                ),
                                            },
                                        ]}
                                    />
                                </>
                            ),
                        },
                    ]}
                />
            </Card>

            {/* Modal Ghi nhận thanh toán */}
            <Modal
                title={`Ghi nhận thanh toán — ${payTarget?.feeName || ''}`}
                open={Boolean(payTarget)}
                onCancel={() => setPayTarget(null)}
                footer={null}
                destroyOnClose
            >
                <Form form={payForm} layout="vertical" onFinish={handleRecordPayment}>
                    <Form.Item
                        name="amount"
                        label={
                            payTarget?.isVoluntary
                                ? 'Số tiền đóng góp (tự do, để trống nếu không đóng)'
                                : 'Số tiền nộp (hỗ trợ nộp một phần)'
                        }
                    >
                        <InputNumber
                            min={0}
                            step={10000}
                            style={{ width: '100%' }}
                            placeholder="Nhập số tiền (VNĐ)"
                            formatter={(v) => `${v}`.replace(/\B(?=(\d{3})+(?!\d))/g, ',')}
                            parser={(v) => v?.replace(/\$\s?|(,*)/g, '')}
                        />
                    </Form.Item>
                    <Space style={{ width: '100%' }} size={12}>
                        <Form.Item
                            name="paidAt"
                            label="Ngày nộp"
                            rules={[{ required: true, message: 'Chọn ngày nộp' }]}
                            style={{ flex: 1 }}
                        >
                            <DatePicker format="YYYY-MM-DD" style={{ width: '100%' }} />
                        </Form.Item>
                        <Form.Item
                            name="method"
                            label="Hình thức"
                            rules={[{ required: true, message: 'Chọn hình thức' }]}
                            style={{ flex: 1 }}
                        >
                            <Select
                                options={[
                                    { value: 'Tiền mặt', label: 'Tiền mặt' },
                                    { value: 'Chuyển khoản', label: 'Chuyển khoản' },
                                ]}
                            />
                        </Form.Item>
                    </Space>
                    <Form.Item
                        name="collector"
                        label="Người thu"
                        rules={[{ required: true, whitespace: true, message: 'Nhập tên người thu' }]}
                    >
                        <Input />
                    </Form.Item>
                    <Form.Item name="note" label="Ghi chú">
                        <Input.TextArea rows={2} placeholder="Ghi chú thêm..." />
                    </Form.Item>
                    <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
                        <Button onClick={() => setPayTarget(null)}>Hủy</Button>
                        <Button type="primary" htmlType="submit">
                            Xác nhận thu tiền
                        </Button>
                    </div>
                </Form>
            </Modal>

            {/* Modal Hủy phiếu thu */}
            <Modal
                title={`Hủy phiếu thu ${cancelTarget?.receiptNo || ''}`}
                open={Boolean(cancelTarget)}
                onCancel={() => setCancelTarget(null)}
                footer={null}
                destroyOnClose
            >
                <Form form={cancelForm} layout="vertical" onFinish={handleCancelReceipt}>
                    <Form.Item
                        name="reason"
                        label="Lý do hủy phiếu"
                        rules={[{ required: true, whitespace: true, message: 'Vui lòng nhập lý do hủy' }]}
                    >
                        <Input.TextArea rows={3} placeholder="Nhập lý do hủy / điều chỉnh phiếu thu..." />
                    </Form.Item>
                    <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
                        <Button onClick={() => setCancelTarget(null)}>Đóng</Button>
                        <Button type="primary" danger htmlType="submit">
                            Xác nhận hủy phiếu
                        </Button>
                    </div>
                </Form>
            </Modal>
        </>
    );
}
