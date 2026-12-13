import {
    ApartmentOutlined,
    CarOutlined,
    DollarOutlined,
    PlusOutlined,
    SearchOutlined,
    TeamOutlined,
    ThunderboltOutlined,
    WalletOutlined,
} from '@ant-design/icons';
import { App, Button, Card, Col, DatePicker, Empty, Modal, Row, Space, Spin, Table, Tag, Tooltip, Typography } from 'antd';
import dayjs from 'dayjs';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { getErrorMessage } from '../api/axiosClient';
import { getApartmentsOrFallback } from '../api/residencyApi';
import {
    getContributionDetail,
    getContributionStatistics,
    getDashboardStatistics,
    getDebtStatistics,
    getUtilityStatistics,
} from '../api/statisticApi';
import ApartmentFinancialSummary from '../components/ApartmentFinancialSummary';
import ApartmentSelect from '../components/ApartmentSelect';
import PageHeader from '../components/PageHeader';
import { CHART_COLORS } from '../theme/theme';
import { getCurrentUser, hasRole } from '../utils/auth';
import { MONTH_FORMAT } from '../utils/date';
import { UTILITY_TYPE } from '../utils/enums';
import { formatCurrency, formatDate, formatDateTime } from '../utils/format';

const TREND_MONTHS = 6;

/** 12500000 -> "12,5tr" */
const shortMoney = (value) => {
    const n = Number(value || 0);
    if (n >= 1e9) return `${(n / 1e9).toLocaleString('vi-VN', { maximumFractionDigits: 1 })}tỷ`;
    if (n >= 1e6) return `${(n / 1e6).toLocaleString('vi-VN', { maximumFractionDigits: 1 })}tr`;
    if (n >= 1e3) return `${Math.round(n / 1e3)}k`;
    return String(n);
};

/** Gọi fetcher (bọc useCallback) mỗi khi nó đổi; trả { data, loading }. Lỗi hiện qua message và để data = null. */
function useLoad(fetcher, errorText) {
    const { message } = App.useApp();
    const [state, setState] = useState({ data: null, loading: true });
    useEffect(() => {
        let active = true;
        setState((prev) => ({ ...prev, loading: true }));
        fetcher()
            .then((data) => active && setState({ data, loading: false }))
            .catch((error) => {
                if (!active) return;
                setState({ data: null, loading: false });
                message.error(getErrorMessage(error, errorText));
            });
        return () => {
            active = false;
        };
    }, [fetcher, errorText, message]);
    return state;
}

function KpiCard({ title, value, subtitle, icon, iconBg, iconColor, valueColor, loading }) {
    return (
        <Card className="kpi-card" size="small" loading={loading} style={{ height: '100%' }} styles={{ body: { padding: 20 } }}>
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
                    <Typography.Text type="secondary" style={{ fontSize: 12 }}>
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

function Legend({ color, children }) {
    return (
        <Space size={6}>
            <span style={{ width: 10, height: 10, borderRadius: 3, backgroundColor: color, display: 'inline-block' }} />
            <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                {children}
            </Typography.Text>
        </Space>
    );
}

/** Cột đôi mỗi tháng: phải thu (nhạt) và đã thu (đậm). data: [{ label, due, paid }] */
function MonthlyBarChart({ data }) {
    const max = Math.max(...data.map((d) => Math.max(d.due, d.paid)), 1);
    const bar = (value, background) => (
        <div
            style={{
                width: '42%',
                maxWidth: 22,
                height: `${value > 0 ? Math.max((value / max) * 100, 3) : 0}%`,
                background,
                borderRadius: '6px 6px 0 0',
            }}
        />
    );

    return (
        <>
            <Space size={16} style={{ marginBottom: 8 }}>
                <Legend color="var(--bm-border)">Phải thu</Legend>
                <Legend color="var(--bm-primary)">Đã thu</Legend>
            </Space>
            <div
                style={{
                    display: 'flex',
                    alignItems: 'flex-end',
                    gap: 16,
                    height: 220,
                    paddingTop: 24,
                    backgroundImage:
                        'repeating-linear-gradient(to top, var(--bm-border) 0, var(--bm-border) 1px, transparent 1px, transparent 48px)',
                    backgroundPosition: '0 24px',
                }}
            >
                {data.map((item) => (
                    <Tooltip
                        key={item.label}
                        title={
                            <>
                                <div>Kỳ {item.label}</div>
                                <div>Phải thu: {formatCurrency(item.due)}</div>
                                <div>Đã thu: {formatCurrency(item.paid)}</div>
                            </>
                        }
                    >
                        <div style={{ flex: 1, display: 'flex', flexDirection: 'column', alignItems: 'center', height: '100%', cursor: 'pointer' }}>
                            <Typography.Text type="secondary" style={{ fontSize: 11, marginBottom: 4 }}>
                                {shortMoney(item.paid)}
                            </Typography.Text>
                            <div style={{ flex: 1, width: '100%', display: 'flex', alignItems: 'flex-end', justifyContent: 'center', gap: 3 }}>
                                {bar(item.due, 'var(--bm-border)')}
                                {bar(item.paid, 'var(--bm-primary)')}
                            </div>
                            <Typography.Text strong style={{ marginTop: 8, fontSize: 12 }}>
                                {item.label}
                            </Typography.Text>
                        </div>
                    </Tooltip>
                ))}
            </div>
        </>
    );
}

/** Vòng tròn tỉ trọng tiền điện / nước / internet của kỳ, kèm số đã thu / chưa thu từng loại. */
function UtilityDonut({ stats }) {
    const total = Number(stats.totalAmount || 0);
    if (!total) return <Empty description="Chưa có hoá đơn trong kỳ" style={{ padding: '48px 0' }} />;

    const parts = stats.byType.map((t, i) => ({ ...t, color: CHART_COLORS[i % CHART_COLORS.length], percent: (100 * Number(t.totalAmount)) / total }));
    const gradient = parts
        .map((p, i) => {
            const start = parts.slice(0, i).reduce((sum, q) => sum + q.percent, 0);
            return `${p.color} ${start}% ${start + p.percent}%`;
        })
        .join(', ');

    return (
        <div style={{ display: 'flex', alignItems: 'center', gap: 24, flexWrap: 'wrap', minHeight: 230 }}>
            <div
                style={{
                    width: 164,
                    height: 164,
                    borderRadius: '50%',
                    background: `conic-gradient(${gradient})`,
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    flexShrink: 0,
                    margin: '0 auto',
                }}
            >
                <div
                    style={{
                        width: 96,
                        height: 96,
                        borderRadius: '50%',
                        background: 'var(--bm-bg-card)',
                        display: 'flex',
                        flexDirection: 'column',
                        alignItems: 'center',
                        justifyContent: 'center',
                    }}
                >
                    <Typography.Text type="secondary" style={{ fontSize: 11 }}>
                        {stats.totalBills} hoá đơn
                    </Typography.Text>
                    <Typography.Text strong style={{ fontSize: 14 }}>
                        {shortMoney(total)}
                    </Typography.Text>
                </div>
            </div>

            <div style={{ flex: 1, minWidth: 200, display: 'flex', flexDirection: 'column', gap: 12 }}>
                {parts.map((p) => (
                    <div key={p.utilityType}>
                        <div style={{ display: 'flex', justifyContent: 'space-between', gap: 8 }}>
                            <Space size={8}>
                                <span style={{ width: 10, height: 10, borderRadius: '50%', backgroundColor: p.color, display: 'inline-block' }} />
                                <Typography.Text style={{ fontSize: 13 }}>{UTILITY_TYPE[p.utilityType]?.label ?? p.utilityType}</Typography.Text>
                            </Space>
                            <Typography.Text strong style={{ fontSize: 13 }}>
                                {formatCurrency(p.totalAmount)}
                            </Typography.Text>
                        </div>
                        <Typography.Text type="secondary" style={{ fontSize: 12, marginLeft: 18 }}>
                            Đã thu {p.paidBills}/{p.totalBills}
                            {Number(p.unpaidAmount) > 0 && <> · còn {formatCurrency(p.unpaidAmount)}</>}
                        </Typography.Text>
                    </div>
                ))}
            </div>
        </div>
    );
}

/** Gom các dòng công nợ chưa tất toán theo căn, sắp theo số tiền còn nợ giảm dần. */
function groupDebtsByApartment(items) {
    const today = dayjs().startOf('day');
    const map = new Map();
    items.forEach((d) => {
        const row = map.get(d.apartmentId) ?? {
            apartmentId: d.apartmentId,
            apartmentCode: d.apartmentCode,
            ownerName: d.ownerName,
            count: 0,
            remaining: 0,
            overdueDays: 0,
        };
        row.count += 1;
        row.remaining += Number(d.amountRemaining || 0);
        if (d.dueDate) row.overdueDays = Math.max(row.overdueDays, today.diff(dayjs(d.dueDate), 'day'));
        map.set(d.apartmentId, row);
    });
    return [...map.values()].sort((a, b) => b.remaining - a.remaining);
}

/** Popup chi tiết một đợt đóng góp tự nguyện (GET /statistics/contributions/{id}). */
function ContributionDetailModal({ campaignId, onClose }) {
    const fetchDetail = useCallback(
        () => (campaignId ? getContributionDetail(campaignId) : Promise.resolve(null)),
        [campaignId]
    );
    const { data, loading } = useLoad(fetchDetail, 'Không tải được chi tiết đợt đóng góp');

    return (
        <Modal open={Boolean(campaignId)} title={data?.campaignTitle ?? 'Đợt đóng góp'} onCancel={onClose} footer={null} width={720}>
            <Spin spinning={loading}>
                {data && (
                    <Typography.Paragraph type="secondary">
                        {formatDate(data.startDate)} – {formatDate(data.dueDate)} · {data.participatingApartments} hộ đóng góp · Tổng{' '}
                        <Typography.Text strong>{formatCurrency(data.totalCollected)}</Typography.Text>
                    </Typography.Paragraph>
                )}
                <Table
                    rowKey="paymentId"
                    size="small"
                    dataSource={data?.details ?? []}
                    pagination={{ pageSize: 8, hideOnSinglePage: true }}
                    locale={{ emptyText: 'Chưa có hộ nào đóng góp' }}
                    columns={[
                        { title: 'Căn hộ', dataIndex: 'apartmentCode', width: 90 },
                        { title: 'Người nộp', dataIndex: 'payerName', render: (v, r) => v || r.ownerName },
                        { title: 'Thời gian', dataIndex: 'paymentDate', width: 140, render: formatDateTime },
                        { title: 'Người thu', dataIndex: 'collectedByName', width: 120 },
                        { title: 'Số tiền', dataIndex: 'amountPaid', align: 'right', width: 130, render: formatCurrency },
                    ]}
                />
            </Spin>
        </Modal>
    );
}

/** Popup tra cứu tổng hợp tài chính của một căn. */
function ApartmentLookupModal({ open, apartments, onClose }) {
    const [apartmentId, setApartmentId] = useState();

    return (
        <Modal open={open} title="Tra cứu tài chính căn hộ" onCancel={onClose} footer={null} width={820} destroyOnHidden>
            <ApartmentSelect
                apartments={apartments}
                placeholder="Chọn căn hộ"
                value={apartmentId}
                onChange={setApartmentId}
                style={{ width: 280, marginBottom: 16 }}
            />
            {apartmentId ? <ApartmentFinancialSummary apartmentId={apartmentId} /> : <Empty description="Chọn một căn để xem công nợ" />}
        </Modal>
    );
}

/**
 * Tổng quan (Luồng 6). Số liệu từ /statistics; bộ chọn tháng áp cho các chỉ tiêu theo kỳ và biểu đồ.
 * Số căn, nhân khẩu, xe và công nợ theo căn là số liệu hiện tại của toàn hệ thống.
 */
export default function DashboardPage() {
    const user = getCurrentUser();
    const navigate = useNavigate();
    // Lối tắt sang đợt thu / thu phí / tiện ích chỉ dành cho ACCOUNTANT (vai trò khác bị chặn 403).
    const isAccountant = hasRole(['ACCOUNTANT']);
    const [period, setPeriod] = useState(dayjs().startOf('month'));
    const [contributionId, setContributionId] = useState(null);
    const [lookupOpen, setLookupOpen] = useState(false);
    const [apartments, setApartments] = useState([]);

    const month = period.month() + 1;
    const year = period.year();
    const periodLabel = period.format(MONTH_FORMAT);

    const dashboard = useLoad(
        useCallback(() => getDashboardStatistics({ month, year }), [month, year]),
        'Không tải được số liệu tổng quan'
    );
    const utilities = useLoad(
        useCallback(() => getUtilityStatistics({ month, year }), [month, year]),
        'Không tải được thống kê tiện ích'
    );
    const debts = useLoad(getDebtStatistics, 'Không tải được thống kê công nợ');
    const contributions = useLoad(
        useCallback(() => getContributionStatistics({ year }), [year]),
        'Không tải được thống kê đóng góp'
    );
    // Mỗi cột là currentMonth* của dashboard ở tháng đó (đợt thu đúng tháng + năm).
    const trend = useLoad(
        useCallback(() => {
            const end = dayjs(new Date(year, month - 1, 1));
            return Promise.all(
                Array.from({ length: TREND_MONTHS }, (_, i) => end.subtract(TREND_MONTHS - 1 - i, 'month')).map((m) =>
                    getDashboardStatistics({ month: m.month() + 1, year: m.year() }).then((s) => ({
                        label: m.format('MM/YY'),
                        due: Number(s.currentMonthAmountDue || 0),
                        paid: Number(s.currentMonthAmountPaid || 0),
                    }))
                )
            );
        }, [month, year]),
        'Không tải được biểu đồ thu theo tháng'
    );

    const topDebtors = useMemo(() => groupDebtsByApartment(debts.data?.debtItems ?? []).slice(0, 5), [debts.data]);
    const debtorCount = useMemo(() => new Set((debts.data?.debtItems ?? []).map((d) => d.apartmentId)).size, [debts.data]);

    const openLookup = () => {
        setLookupOpen(true);
        if (apartments.length) return;
        // ADMIN không xem được /apartments: lấy danh sách căn từ các dòng công nợ.
        getApartmentsOrFallback(() =>
            getDebtStatistics().then((r) =>
                [...r.completedItems, ...r.debtItems].map((d) => ({ id: d.apartmentId, apartmentCode: d.apartmentCode, ownerName: d.ownerName }))
            )
        )
            .then(setApartments)
            .catch(() => {});
    };

    const s = dashboard.data;
    const kpiLoading = dashboard.loading && !s;

    const debtColumns = [
        { title: 'Căn hộ', dataIndex: 'apartmentCode', render: (text) => <Typography.Text strong>{text}</Typography.Text> },
        { title: 'Chủ căn', dataIndex: 'ownerName', render: (v) => v || '—' },
        { title: 'Số khoản', dataIndex: 'count', align: 'right', width: 80 },
        {
            title: 'Còn nợ',
            dataIndex: 'remaining',
            align: 'right',
            render: (val) => <Typography.Text type="danger">{formatCurrency(val)}</Typography.Text>,
        },
        {
            title: 'Quá hạn',
            dataIndex: 'overdueDays',
            align: 'right',
            width: 90,
            render: (days) => (days > 0 ? <Tag color={days >= 30 ? 'red' : 'orange'}>{days} ngày</Tag> : <Tag>Chưa đến hạn</Tag>),
        },
    ];

    const contributionColumns = [
        { title: 'Đợt đóng góp', dataIndex: 'campaignTitle', render: (v) => <Typography.Link>{v}</Typography.Link> },
        { title: 'Số hộ', dataIndex: 'participatingApartments', align: 'right', width: 70 },
        { title: 'Đã thu', dataIndex: 'totalCollected', align: 'right', render: formatCurrency },
    ];

    return (
        <>
            <PageHeader
                title="Tổng quan"
                extra={
                    <Space wrap>
                        <DatePicker
                            picker="month"
                            format={MONTH_FORMAT}
                            value={period}
                            onChange={(v) => v && setPeriod(v)}
                            allowClear={false}
                            style={{ width: 120 }}
                        />
                        <Button icon={<SearchOutlined />} onClick={openLookup}>
                            Tra cứu căn hộ
                        </Button>
                        {isAccountant && (
                            <Button icon={<WalletOutlined />} onClick={() => navigate('/payments')}>
                                Ghi nhận thu phí
                            </Button>
                        )}
                        {isAccountant && (
                            <Button type="primary" icon={<PlusOutlined />} onClick={() => navigate('/fee-campaigns')}>
                                Tạo đợt thu
                            </Button>
                        )}
                    </Space>
                }
            />

            <Typography.Paragraph type="secondary" style={{ marginBottom: 16 }}>
                Xin chào <strong>{user?.fullName || 'bạn'}</strong>, dưới đây là tình hình vận hành chung cư BlueMoon kỳ {periodLabel}.
            </Typography.Paragraph>

            <Row gutter={[16, 16]} style={{ marginBottom: 16 }}>
                <Col xs={24} sm={12} lg={8} xl={5}>
                    <KpiCard
                        loading={kpiLoading}
                        title="Căn hộ"
                        value={s?.totalApartments ?? '—'}
                        subtitle={s && `${s.occupiedApartments} đang ở · ${s.vacantApartments} trống`}
                        icon={<ApartmentOutlined />}
                        iconBg="rgba(30, 94, 255, 0.1)"
                        iconColor="var(--bm-primary)"
                    />
                </Col>
                <Col xs={24} sm={12} lg={8} xl={5}>
                    <KpiCard
                        loading={kpiLoading}
                        title="Nhân khẩu"
                        value={s?.activeResidents ?? '—'}
                        subtitle={s && `${s.permanentResidents} thường trú · ${s.temporaryResidents} tạm trú · ${s.absentResidents} tạm vắng`}
                        icon={<TeamOutlined />}
                        iconBg="rgba(14, 165, 233, 0.12)"
                        iconColor="var(--bm-info)"
                    />
                </Col>
                <Col xs={24} sm={12} lg={8} xl={4}>
                    <KpiCard
                        loading={kpiLoading}
                        title="Xe đang gửi"
                        value={s?.activeVehicles ?? '—'}
                        subtitle={s && `${s.motorbikeCount} xe máy · ${s.carCount} ô tô`}
                        icon={<CarOutlined />}
                        iconBg="rgba(139, 92, 246, 0.12)"
                        iconColor="#8B5CF6"
                    />
                </Col>
                <Col xs={24} sm={12} lg={12} xl={5}>
                    <KpiCard
                        loading={kpiLoading}
                        title={`Đã thu phí kỳ ${periodLabel}`}
                        value={s ? formatCurrency(s.currentMonthAmountPaid) : '—'}
                        subtitle={s && `/ ${formatCurrency(s.currentMonthAmountDue)} · ${s.currentMonthUnpaidCount} khoản chưa đủ`}
                        icon={<DollarOutlined />}
                        iconBg="rgba(22, 163, 74, 0.12)"
                        iconColor="var(--bm-success)"
                        valueColor="var(--bm-success)"
                    />
                </Col>
                <Col xs={24} sm={24} lg={12} xl={5}>
                    <KpiCard
                        loading={kpiLoading}
                        title={`Tiện ích chưa thu kỳ ${periodLabel}`}
                        value={s ? formatCurrency(s.utilityUnpaidAmount) : '—'}
                        subtitle={s && `${s.utilityUnpaidCount} hoá đơn · đã thu ${formatCurrency(s.utilityPaidAmount)}`}
                        icon={<ThunderboltOutlined />}
                        iconBg="rgba(220, 38, 38, 0.1)"
                        iconColor="var(--bm-error)"
                        valueColor="var(--bm-error)"
                    />
                </Col>
            </Row>

            <Row gutter={[16, 16]} style={{ marginBottom: 16 }}>
                <Col xs={24} lg={14}>
                    <Card title={`Thu phí ${TREND_MONTHS} tháng đến ${periodLabel}`}>
                        <Spin spinning={trend.loading}>
                            {trend.data ? <MonthlyBarChart data={trend.data} /> : <div style={{ height: 250 }} />}
                        </Spin>
                    </Card>
                </Col>
                <Col xs={24} lg={10}>
                    <Card
                        title={`Điện, nước, internet kỳ ${periodLabel}`}
                        extra={
                            isAccountant && (
                                <Button type="link" size="small" onClick={() => navigate('/utility-bills')}>
                                    Chi tiết
                                </Button>
                            )
                        }
                    >
                        <Spin spinning={utilities.loading}>
                            {utilities.data ? <UtilityDonut stats={utilities.data} /> : <div style={{ height: 230 }} />}
                        </Spin>
                    </Card>
                </Col>
            </Row>

            <Row gutter={[16, 16]}>
                <Col xs={24} lg={14}>
                    <Card
                        title={`Căn còn nợ phí nhiều nhất${debtorCount ? ` (${debtorCount} căn còn nợ)` : ''}`}
                        extra={
                            debts.data && (
                                <Tooltip title={`Đã thu ${formatCurrency(debts.data.totalAmountPaid)} / ${formatCurrency(debts.data.totalAmountDue)} phí bắt buộc và gửi xe, mọi kỳ`}>
                                    <Tag color="blue">Tỷ lệ thu {Number(debts.data.collectionRate).toLocaleString('vi-VN')}%</Tag>
                                </Tooltip>
                            )
                        }
                    >
                        <Table
                            rowKey="apartmentId"
                            loading={debts.loading}
                            dataSource={topDebtors}
                            columns={debtColumns}
                            pagination={false}
                            size="small"
                            locale={{ emptyText: 'Không có căn nào còn nợ phí' }}
                        />
                    </Card>
                </Col>
                <Col xs={24} lg={10}>
                    <Card title={`Đóng góp tự nguyện năm ${year}`}>
                        <Table
                            rowKey="campaignId"
                            loading={contributions.loading}
                            dataSource={contributions.data ?? []}
                            columns={contributionColumns}
                            pagination={{ pageSize: 5, hideOnSinglePage: true }}
                            size="small"
                            locale={{ emptyText: 'Chưa có đợt đóng góp nào trong năm' }}
                            onRow={(record) => ({ onClick: () => setContributionId(record.campaignId), style: { cursor: 'pointer' } })}
                        />
                    </Card>
                </Col>
            </Row>

            <ContributionDetailModal campaignId={contributionId} onClose={() => setContributionId(null)} />
            <ApartmentLookupModal open={lookupOpen} apartments={apartments} onClose={() => setLookupOpen(false)} />
        </>
    );
}
