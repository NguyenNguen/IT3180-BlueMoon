import {
    ApartmentOutlined,
    CalendarOutlined,
    DollarOutlined,
    ExclamationCircleOutlined,
    PlusOutlined,
    TeamOutlined,
    WalletOutlined,
} from '@ant-design/icons';
import {
    Button,
    Card,
    Col,
    Progress,
    Row,
    Space,
    Table,
    Tag,
    Tooltip,
    Typography,
} from 'antd';
import { useNavigate } from 'react-router-dom';
import PageHeader from '../components/PageHeader';
import { CHART_COLORS } from '../theme/theme';
import { getCurrentUser } from '../utils/auth';

const formatCurrency = (value) =>
    new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' }).format(value);

const STATS = {
    totalApartments: 120,
    occupiedApartments: 108,
    vacantApartments: 12,
    totalResidents: 386,
    openCampaigns: 3,
    collectedThisMonth: 142500000,
    debtHouseholds: 14,
};

const MONTHLY_REVENUE = [
    { month: 'T7', amount: 118000000 },
    { month: 'T8', amount: 126500000 },
    { month: 'T9', amount: 121000000 },
    { month: 'T10', amount: 134000000 },
    { month: 'T11', amount: 138200000 },
    { month: 'T12', amount: 142500000 },
];

const FEE_DISTRIBUTION = [
    { name: 'Phí quản lý', value: 45, color: CHART_COLORS[0] },
    { name: 'Điện, nước, internet', value: 28, color: CHART_COLORS[1] },
    { name: 'Phí gửi xe', value: 19, color: CHART_COLORS[2] },
    { name: 'Phí dịch vụ khác', value: 8, color: CHART_COLORS[3] },
];

const LONGEST_DEBT_HOUSEHOLDS = [
    { key: '1', apartment: 'A12-04', owner: 'Nguyễn Văn Hùng', amount: 4850000, overdueDays: 45 },
    { key: '2', apartment: 'B05-09', owner: 'Trần Thị Mai', amount: 3200000, overdueDays: 32 },
    { key: '3', apartment: 'A08-02', owner: 'Lê Hoàng Nam', amount: 2650000, overdueDays: 24 },
    { key: '4', apartment: 'C11-06', owner: 'Phạm Minh Tuấn', amount: 1900000, overdueDays: 18 },
];

const EXPIRING_CAMPAIGNS = [
    { key: '1', name: 'Phí quản lý tháng 12/2026', deadline: '15/12/2026', paid: 96, total: 108 },
    { key: '2', name: 'Tiền nước & Internet T12', deadline: '18/12/2026', paid: 82, total: 108 },
    { key: '3', name: 'Phí gửi xe tháng 12/2026', deadline: '20/12/2026', paid: 74, total: 95 },
];

function KpiCard({ title, value, subtitle, icon, iconBg, iconColor, valueColor }) {
    return (
        <Card className="kpi-card" size="small" style={{ height: '100%' }} styles={{ body: { padding: 20 } }}>
            <div style={{ display: 'flex', alignItems: 'flex-start', justifyContent: 'space-between', gap: 8 }}>
                <div style={{ flex: 1, minWidth: 0 }}>
                    <Typography.Text type="secondary" style={{ fontSize: 13, fontWeight: 500 }}>
                        {title}
                    </Typography.Text>
                    <div
                        style={{
                            fontSize: 21,
                            fontWeight: 700,
                            lineHeight: 1.25,
                            marginTop: 6,
                            marginBottom: 4,
                            color: valueColor || 'var(--bm-text-primary)',
                            whiteSpace: 'nowrap',
                        }}
                    >
                        {value}
                    </div>
                    <Typography.Text type="secondary" style={{ fontSize: 12, whiteSpace: 'nowrap' }}>
                        {subtitle}
                    </Typography.Text>
                </div>
                <div
                    style={{
                        width: 42,
                        height: 42,
                        borderRadius: 10,
                        backgroundColor: iconBg,
                        color: iconColor,
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center',
                        fontSize: 20,
                        flexShrink: 0,
                    }}
                >
                    {icon}
                </div>
            </div>
        </Card>
    );
}

function MonthlyBarChart({ data }) {
    const maxAmount = Math.max(...data.map((d) => d.amount), 1);

    return (
        <div
            style={{
                position: 'relative',
                display: 'flex',
                alignItems: 'flex-end',
                gap: 16,
                height: 230,
                paddingTop: 28,
                backgroundImage:
                    'repeating-linear-gradient(to top, var(--bm-border) 0, var(--bm-border) 1px, transparent 1px, transparent 48px)',
                backgroundPosition: '0 28px',
            }}
        >
            {data.map((item) => {
                const heightPercent = Math.round((item.amount / maxAmount) * 100);
                return (
                    <div
                        key={item.month}
                        style={{
                            flex: 1,
                            display: 'flex',
                            flexDirection: 'column',
                            alignItems: 'center',
                            height: '100%',
                            justifyContent: 'flex-end',
                        }}
                    >
                        <Typography.Text type="secondary" style={{ fontSize: 11, marginBottom: 6 }}>
                            {(item.amount / 1000000).toFixed(0)}tr
                        </Typography.Text>
                        <Tooltip title={`${item.month}: ${formatCurrency(item.amount)}`}>
                            <div
                                style={{
                                    width: '100%',
                                    maxWidth: 42,
                                    height: `${Math.max(heightPercent, 10)}%`,
                                    background: 'var(--bm-primary)',
                                    borderRadius: '8px 8px 0 0',
                                    transition: 'all var(--bm-transition)',
                                    cursor: 'pointer',
                                }}
                            />
                        </Tooltip>
                        <Typography.Text strong style={{ marginTop: 8, fontSize: 12 }}>
                            {item.month}
                        </Typography.Text>
                    </div>
                );
            })}
        </div>
    );
}

function FeePieChart({ data }) {
    const gradientParts = data.reduce((acc, item) => {
        const start = acc.length ? acc[acc.length - 1].end : 0;
        const end = start + item.value;
        acc.push({ ...item, start, end });
        return acc;
    }, []);

    const conicGradient = gradientParts
        .map((part) => `${part.color} ${part.start}% ${part.end}%`)
        .join(', ');

    return (
        <div style={{ display: 'flex', alignItems: 'center', gap: 24, flexWrap: 'wrap', minHeight: 230 }}>
            <div
                style={{
                    width: 164,
                    height: 164,
                    borderRadius: '50%',
                    background: `conic-gradient(${conicGradient})`,
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    flexShrink: 0,
                    margin: '0 auto',
                }}
            >
                <div
                    style={{
                        width: 88,
                        height: 88,
                        borderRadius: '50%',
                        background: 'var(--bm-bg-card)',
                        display: 'flex',
                        flexDirection: 'column',
                        alignItems: 'center',
                        justifyContent: 'center',
                    }}
                >
                    <Typography.Text type="secondary" style={{ fontSize: 11 }}>
                        Tổng thu
                    </Typography.Text>
                    <Typography.Text strong style={{ fontSize: 14 }}>
                        100%
                    </Typography.Text>
                </div>
            </div>

            <div style={{ flex: 1, minWidth: 180, display: 'flex', flexDirection: 'column', gap: 12 }}>
                {data.map((item) => (
                    <div
                        key={item.name}
                        style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8 }}
                    >
                        <Space size={8}>
                            <span
                                style={{
                                    width: 10,
                                    height: 10,
                                    borderRadius: '50%',
                                    backgroundColor: item.color,
                                    display: 'inline-block',
                                }}
                            />
                            <Typography.Text style={{ fontSize: 13 }}>{item.name}</Typography.Text>
                        </Space>
                        <Typography.Text strong style={{ fontSize: 13 }}>
                            {item.value}%
                        </Typography.Text>
                    </div>
                ))}
            </div>
        </div>
    );
}

export default function DashboardPage() {
    const user = getCurrentUser();
    const navigate = useNavigate();

    const debtColumns = [
        {
            title: 'Căn hộ',
            dataIndex: 'apartment',
            key: 'apartment',
            render: (text) => <Typography.Text strong>{text}</Typography.Text>,
        },
        { title: 'Chủ hộ', dataIndex: 'owner', key: 'owner' },
        {
            title: 'Số tiền nợ',
            dataIndex: 'amount',
            key: 'amount',
            align: 'right',
            render: (val) => <Typography.Text type="danger">{formatCurrency(val)}</Typography.Text>,
        },
        {
            title: 'Quá hạn',
            dataIndex: 'overdueDays',
            key: 'overdueDays',
            align: 'right',
            render: (days) => <Tag color={days >= 30 ? 'red' : 'orange'}>{days} ngày</Tag>,
        },
    ];

    const campaignColumns = [
        { title: 'Đợt thu', dataIndex: 'name', key: 'name' },
        {
            title: 'Hạn nộp',
            dataIndex: 'deadline',
            key: 'deadline',
            render: (date) => <Tag color="blue">{date}</Tag>,
        },
        {
            title: 'Tiến độ',
            key: 'progress',
            width: 160,
            render: (_, record) => {
                const percent = Math.round((record.paid / record.total) * 100);
                return (
                    <Tooltip title={`${record.paid}/${record.total} hộ đã đóng`}>
                        <Progress percent={percent} size="small" />
                    </Tooltip>
                );
            },
        },
    ];

    return (
        <>
            <PageHeader
                title="Tổng quan"
                extra={
                    <Space wrap>
                        <Button
                            type="primary"
                            icon={<PlusOutlined />}
                            onClick={() => navigate('/fee-campaigns')}
                        >
                            Tạo đợt thu
                        </Button>
                        <Button
                            icon={<WalletOutlined />}
                            onClick={() => navigate('/payments')}
                        >
                            Ghi nhận thu phí
                        </Button>
                    </Space>
                }
            />

            <Typography.Paragraph type="secondary" style={{ marginBottom: 16 }}>
                Xin chào <strong>{user?.fullName || 'Quản trị viên'}</strong>, dưới đây là tình hình vận hành chung cư BlueMoon.
            </Typography.Paragraph>

            <Row gutter={[16, 16]} style={{ marginBottom: 16 }}>
                <Col xs={24} sm={12} lg={8} xl={4}>
                    <KpiCard
                        title="Tổng căn hộ"
                        value={STATS.totalApartments}
                        subtitle={`${STATS.occupiedApartments} đang ở / ${STATS.vacantApartments} trống`}
                        icon={<ApartmentOutlined />}
                        iconBg="rgba(30, 94, 255, 0.1)"
                        iconColor="var(--bm-primary)"
                    />
                </Col>
                <Col xs={24} sm={12} lg={8} xl={5}>
                    <KpiCard
                        title="Tổng nhân khẩu"
                        value={STATS.totalResidents}
                        subtitle="Cư dân đang sinh sống"
                        icon={<TeamOutlined />}
                        iconBg="rgba(14, 165, 233, 0.12)"
                        iconColor="var(--bm-info)"
                    />
                </Col>
                <Col xs={24} sm={12} lg={8} xl={5}>
                    <KpiCard
                        title="Đợt thu đang mở"
                        value={STATS.openCampaigns}
                        subtitle="Đang trong thời gian thu"
                        icon={<CalendarOutlined />}
                        iconBg="rgba(245, 158, 11, 0.12)"
                        iconColor="var(--bm-warning)"
                    />
                </Col>
                <Col xs={24} sm={12} lg={12} xl={5}>
                    <KpiCard
                        title="Đã thu tháng này"
                        value={formatCurrency(STATS.collectedThisMonth)}
                        subtitle="Cập nhật tháng hiện tại"
                        icon={<DollarOutlined />}
                        iconBg="rgba(22, 163, 74, 0.12)"
                        iconColor="var(--bm-success)"
                        valueColor="var(--bm-success)"
                    />
                </Col>
                <Col xs={24} sm={12} lg={12} xl={5}>
                    <KpiCard
                        title="Số hộ còn nợ"
                        value={STATS.debtHouseholds}
                        subtitle="Cần nhắc nộp phí"
                        icon={<ExclamationCircleOutlined />}
                        iconBg="rgba(220, 38, 38, 0.1)"
                        iconColor="var(--bm-error)"
                        valueColor="var(--bm-error)"
                    />
                </Col>
            </Row>

            <Row gutter={[16, 16]} style={{ marginBottom: 16 }}>
                <Col xs={24} lg={14}>
                    <Card title="Thu theo tháng (6 tháng gần nhất)">
                        <MonthlyBarChart data={MONTHLY_REVENUE} />
                    </Card>
                </Col>
                <Col xs={24} lg={10}>
                    <Card title="Tỷ lệ theo loại phí">
                        <FeePieChart data={FEE_DISTRIBUTION} />
                    </Card>
                </Col>
            </Row>

            <Row gutter={[16, 16]}>
                <Col xs={24} lg={12}>
                    <Card
                        title="Hộ nợ lâu nhất"
                        extra={
                            <Button type="link" size="small" onClick={() => navigate('/payments')}>
                                Xem tất cả
                            </Button>
                        }
                    >
                        <Table
                            dataSource={LONGEST_DEBT_HOUSEHOLDS}
                            columns={debtColumns}
                            pagination={false}
                            size="small"
                        />
                    </Card>
                </Col>
                <Col xs={24} lg={12}>
                    <Card
                        title="Đợt thu sắp hết hạn"
                        extra={
                            <Button type="link" size="small" onClick={() => navigate('/fee-campaigns')}>
                                Xem tất cả
                            </Button>
                        }
                    >
                        <Table
                            dataSource={EXPIRING_CAMPAIGNS}
                            columns={campaignColumns}
                            pagination={false}
                            size="small"
                        />
                    </Card>
                </Col>
            </Row>
        </>
    );
}
