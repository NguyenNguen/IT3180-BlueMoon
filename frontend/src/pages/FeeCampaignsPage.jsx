import { DeleteOutlined, EditOutlined, EyeOutlined, PlusOutlined, SearchOutlined, ThunderboltOutlined } from '@ant-design/icons';
import {
    App,
    Button,
    Card,
    Col,
    DatePicker,
    Drawer,
    Empty,
    Input,
    Popconfirm,
    Row,
    Select,
    Space,
    Statistic,
    Table,
    Tag,
    Typography,
} from 'antd';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { getErrorMessage } from '../api/axiosClient';
import {
    createFeeCampaign,
    deleteFeeCampaign,
    generatePayments,
    getCampaignPayments,
    getFeeCampaigns,
    getFeeTypes,
    updateFeeCampaign,
} from '../api/feeApi';
import EnumTag from '../components/EnumTag';
import FeeCampaignFormModal from '../components/FeeCampaignFormModal';
import PageHeader from '../components/PageHeader';
import { hasRole } from '../utils/auth';
import { FEE_CATEGORY, PAYMENT_STATUS, VEHICLE_TYPE } from '../utils/enums';
import { formatCurrency, formatDate, formatDateTime } from '../utils/format';
import { byDate, byEnumLabel, byNumber, byText, matchesSearch } from '../utils/table';

const MONTH_OPTIONS = Array.from({ length: 12 }, (_, i) => ({ value: i + 1, label: `Tháng ${i + 1}` }));

const formatPeriod = (c) =>
    c.billingMonth ? `${String(c.billingMonth).padStart(2, '0')}/${c.billingYear}` : `Năm ${c.billingYear}`;

const sumBy = (list, key) => list.reduce((sum, item) => sum + Number(item[key] || 0), 0);

/** So sánh kỳ thu: theo năm rồi theo tháng (đợt theo năm, không có tháng, đứng trước các tháng của năm đó). */
const byPeriod = (a, b) => a.billingYear - b.billingYear || (a.billingMonth ?? 0) - (b.billingMonth ?? 0);

/** Nút sinh công nợ: đợt tự nguyện không sinh nợ (backend trả 400). */
function GenerateButton({ campaign, onGenerate, label, ...props }) {
    if (campaign.feeCategory === 'TU_NGUYEN') return null;
    return (
        <Popconfirm
            title="Sinh công nợ cho đợt thu này?"
            description="Tạo khoản phải nộp cho các căn đang ở. Căn đã có công nợ trong đợt sẽ được bỏ qua."
            onConfirm={() => onGenerate(campaign)}
            okText="Sinh công nợ"
            cancelText="Huỷ"
        >
            <Button icon={<ThunderboltOutlined />} title="Sinh công nợ" {...props}>
                {label}
            </Button>
        </Popconfirm>
    );
}

/** Chi tiết đợt thu: danh sách công nợ của từng căn (GET /payments?campaignId=). */
function CampaignDetailDrawer({ campaign, reloadKey, onClose, onGenerate }) {
    const { message } = App.useApp();
    const [payments, setPayments] = useState([]);
    const [loading, setLoading] = useState(false);

    useEffect(() => {
        if (!campaign) return;
        setLoading(true);
        getCampaignPayments(campaign.id)
            .then(setPayments)
            .catch((error) => message.error(getErrorMessage(error, 'Không tải được công nợ của đợt thu')))
            .finally(() => setLoading(false));
    }, [campaign, reloadKey, message]);

    const totalDue = sumBy(payments, 'amountDue');
    const totalPaid = sumBy(payments, 'amountPaid');
    const isVoluntary = campaign?.feeCategory === 'TU_NGUYEN';

    return (
        <Drawer
            title={campaign?.title}
            open={Boolean(campaign)}
            onClose={onClose}
            size="large"
            extra={campaign && <GenerateButton campaign={campaign} onGenerate={onGenerate} type="primary" label="Sinh công nợ" />}
        >
            {campaign && (
                <>
                    <Typography.Paragraph type="secondary">
                        {campaign.feeTypeName} · Kỳ {formatPeriod(campaign)} · Hạn nộp{' '}
                        {campaign.dueDate ? formatDate(campaign.dueDate) : 'không giới hạn'}
                        {!isVoluntary && ` · Đơn giá chốt ${formatCurrency(campaign.unitPrice)}`}
                    </Typography.Paragraph>
                    <Row gutter={16} style={{ marginBottom: 20 }}>
                        {!isVoluntary && (
                            <Col span={8}>
                                <Card size="small">
                                    <Statistic title="Tổng phải thu" value={totalDue} formatter={formatCurrency} />
                                </Card>
                            </Col>
                        )}
                        <Col span={8}>
                            <Card size="small">
                                <Statistic
                                    title={isVoluntary ? 'Tổng đóng góp' : 'Đã thu'}
                                    value={totalPaid}
                                    formatter={formatCurrency}
                                    styles={{ content: { color: '#3f8600' } }}
                                />
                            </Card>
                        </Col>
                        {!isVoluntary && (
                            <Col span={8}>
                                <Card size="small">
                                    <Statistic
                                        title="Còn thiếu"
                                        value={Math.max(totalDue - totalPaid, 0)}
                                        formatter={formatCurrency}
                                        styles={{ content: { color: '#cf1322' } }}
                                    />
                                </Card>
                            </Col>
                        )}
                    </Row>
                    <Table
                        rowKey="id"
                        size="small"
                        loading={loading}
                        dataSource={[...payments].sort(byText('apartmentCode'))}
                        pagination={{ pageSize: 10 }}
                        locale={{
                            emptyText: (
                                <Empty
                                    description={
                                        isVoluntary ? 'Chưa có hộ nào đóng góp' : 'Chưa sinh công nợ cho đợt này'
                                    }
                                />
                            ),
                        }}
                        columns={[
                            { title: 'Căn hộ', dataIndex: 'apartmentCode', sorter: byText('apartmentCode') },
                            ...(isVoluntary
                                ? []
                                : [
                                      {
                                          title: 'Phải nộp',
                                          dataIndex: 'amountDue',
                                          align: 'right',
                                          sorter: byNumber('amountDue'),
                                          render: formatCurrency,
                                      },
                                  ]),
                            {
                                title: 'Đã nộp',
                                dataIndex: 'amountPaid',
                                align: 'right',
                                sorter: byNumber('amountPaid'),
                                render: formatCurrency,
                            },
                            {
                                title: 'Trạng thái',
                                dataIndex: 'status',
                                sorter: byEnumLabel('status', PAYMENT_STATUS),
                                render: (v) => <EnumTag map={PAYMENT_STATUS} value={v} />,
                            },
                            { title: 'Ngày nộp', dataIndex: 'paymentDate', sorter: byDate('paymentDate'), render: formatDateTime },
                        ]}
                    />
                </>
            )}
        </Drawer>
    );
}

/**
 * Quản lý đợt thu (Luồng 3B). Xem / tạo / sửa / sinh công nợ / xoá: chỉ ACCOUNTANT.
 */
export default function FeeCampaignsPage() {
    const { message } = App.useApp();
    const canDelete = hasRole(['ACCOUNTANT']);

    const [campaigns, setCampaigns] = useState([]);
    const [feeTypes, setFeeTypes] = useState([]);
    const [loading, setLoading] = useState(false);
    const [filters, setFilters] = useState({ year: undefined, month: undefined, feeTypeId: undefined });
    const [search, setSearch] = useState('');
    const [modal, setModal] = useState({ open: false, campaign: null });
    const [detail, setDetail] = useState(null);
    const [detailReloadKey, setDetailReloadKey] = useState(0);

    const loadCampaigns = useCallback(async () => {
        setLoading(true);
        try {
            setCampaigns(await getFeeCampaigns(filters));
        } catch (error) {
            message.error(getErrorMessage(error, 'Không tải được danh sách đợt thu'));
        } finally {
            setLoading(false);
        }
    }, [filters, message]);

    useEffect(() => {
        loadCampaigns();
    }, [loadCampaigns]);

    useEffect(() => {
        getFeeTypes()
            .then(setFeeTypes)
            .catch((error) => message.error(getErrorMessage(error, 'Không tải được danh mục khoản thu')));
    }, [message]);

    const feeTypeFilterOptions = useMemo(() => feeTypes.map((f) => ({ value: f.id, label: f.name })), [feeTypes]);
    // Mặc định: đợt mới nhất lên đầu; bấm tiêu đề cột để sắp xếp khác.
    const sortedCampaigns = useMemo(
        () =>
            campaigns
                .filter((c) => matchesSearch(search, c.title, c.feeTypeName, c.createdByName))
                .sort((a, b) => byPeriod(b, a) || b.id - a.id),
        [campaigns, search]
    );

    const setFilter = (key) => (value) => setFilters((prev) => ({ ...prev, [key]: value ?? undefined }));
    const closeModal = () => setModal({ open: false, campaign: null });

    const handleSubmit = async (data) => {
        const editing = modal.campaign;
        const saved = editing ? await updateFeeCampaign(editing.id, data) : await createFeeCampaign(data);
        message.success(editing ? `Đã cập nhật đợt thu "${saved.title}"` : `Đã tạo đợt thu "${saved.title}"`);
        closeModal();
        if (detail?.id === saved.id) setDetail(saved);
        loadCampaigns();
    };

    const handleGenerate = async (campaign) => {
        try {
            const result = await generatePayments(campaign.id);
            const skipped = result.skippedCount ? `, bỏ qua ${result.skippedCount} căn đã có công nợ` : '';
            message.success(`${result.message}${skipped}`);
            setDetailReloadKey((k) => k + 1);
        } catch (error) {
            message.error(getErrorMessage(error, 'Không sinh được công nợ'));
        }
    };

    const handleDelete = async (campaign) => {
        try {
            await deleteFeeCampaign(campaign.id);
            message.success(`Đã xoá đợt thu "${campaign.title}"`);
            loadCampaigns();
        } catch (error) {
            message.error(getErrorMessage(error, 'Không xoá được đợt thu'));
        }
    };

    const columns = [
        {
            title: 'Đợt thu',
            dataIndex: 'title',
            sorter: byText('title'),
            render: (title, record) => (
                <div>
                    <Typography.Link strong onClick={() => setDetail(record)}>
                        {title}
                    </Typography.Link>
                    <div>
                        <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                            Khoản thu: {record.feeTypeName}
                        </Typography.Text>
                    </div>
                </div>
            ),
        },
        {
            title: 'Nhóm phí',
            dataIndex: 'feeCategory',
            width: 170,
            sorter: byEnumLabel('feeCategory', FEE_CATEGORY),
            render: (value, record) => (
                <Space size={4} wrap>
                    <EnumTag map={FEE_CATEGORY} value={value} />
                    {record.parkingVehicleType && <Tag>{VEHICLE_TYPE[record.parkingVehicleType]?.label}</Tag>}
                </Space>
            ),
        },
        { title: 'Kỳ thu', key: 'period', width: 110, sorter: byPeriod, render: (_, record) => formatPeriod(record) },
        {
            title: 'Đơn giá chốt',
            dataIndex: 'unitPrice',
            width: 150,
            align: 'right',
            sorter: byNumber((c) => (c.feeCategory === 'TU_NGUYEN' ? null : c.unitPrice)),
            render: (value, record) =>
                record.feeCategory === 'TU_NGUYEN' ? <Typography.Text type="secondary">Tuỳ tâm</Typography.Text> : formatCurrency(value),
        },
        {
            title: 'Thời gian thu',
            key: 'dates',
            width: 210,
            sorter: byDate('startDate'),
            render: (_, record) => `${formatDate(record.startDate)} → ${record.dueDate ? formatDate(record.dueDate) : '…'}`,
        },
        { title: 'Người tạo', dataIndex: 'createdByName', width: 150, sorter: byText('createdByName') },
        {
            title: 'Thao tác',
            key: 'actions',
            width: 160,
            render: (_, record) => (
                <Space size="small">
                    <Button type="text" icon={<EyeOutlined />} title="Chi tiết" onClick={() => setDetail(record)} />
                    <Button type="text" icon={<EditOutlined />} title="Sửa" onClick={() => setModal({ open: true, campaign: record })} />
                    <GenerateButton campaign={record} onGenerate={handleGenerate} type="text" />
                    {canDelete && (
                        <Popconfirm
                            title={`Xoá đợt thu "${record.title}"?`}
                            description="Chỉ xoá được đợt chưa sinh công nợ."
                            onConfirm={() => handleDelete(record)}
                            okText="Xoá"
                            okButtonProps={{ danger: true }}
                            cancelText="Huỷ"
                        >
                            <Button type="text" danger icon={<DeleteOutlined />} title="Xoá" />
                        </Popconfirm>
                    )}
                </Space>
            ),
        },
    ];

    return (
        <>
            <PageHeader
                title="Quản lý đợt thu"
                extra={
                    <Button type="primary" icon={<PlusOutlined />} onClick={() => setModal({ open: true, campaign: null })}>
                        Tạo đợt thu
                    </Button>
                }
            />

            <Card>
                <Space wrap style={{ marginBottom: 16 }}>
                    <Input
                        placeholder="Tìm tên đợt, khoản thu, người tạo..."
                        prefix={<SearchOutlined />}
                        allowClear
                        value={search}
                        onChange={(e) => setSearch(e.target.value)}
                        style={{ width: 280 }}
                    />
                    <DatePicker
                        picker="year"
                        placeholder="Năm"
                        allowClear
                        onChange={(value) => setFilter('year')(value?.year())}
                        style={{ width: 120 }}
                    />
                    <Select
                        placeholder="Tháng"
                        allowClear
                        value={filters.month}
                        onChange={setFilter('month')}
                        options={MONTH_OPTIONS}
                        style={{ width: 120 }}
                    />
                    <Select
                        placeholder="Khoản thu"
                        allowClear
                        showSearch={{ optionFilterProp: 'label' }}
                        value={filters.feeTypeId}
                        onChange={setFilter('feeTypeId')}
                        options={feeTypeFilterOptions}
                        style={{ width: 240 }}
                    />
                </Space>

                <Table
                    rowKey="id"
                    loading={loading}
                    dataSource={sortedCampaigns}
                    columns={columns}
                    pagination={{ pageSize: 10 }}
                    scroll={{ x: 1000 }}
                />
            </Card>

            <FeeCampaignFormModal
                open={modal.open}
                campaign={modal.campaign}
                feeTypes={feeTypes}
                onCancel={closeModal}
                onSubmit={handleSubmit}
            />

            <CampaignDetailDrawer
                campaign={detail}
                reloadKey={detailReloadKey}
                onClose={() => setDetail(null)}
                onGenerate={handleGenerate}
            />
        </>
    );
}
