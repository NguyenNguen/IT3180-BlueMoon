import { DollarOutlined, HeartOutlined, ReloadOutlined, SearchOutlined } from '@ant-design/icons';
import { App, Button, Card, Col, Empty, Input, Row, Select, Space, Statistic, Table, Tabs, Tooltip, Typography } from 'antd';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { getErrorMessage } from '../api/axiosClient';
import { getFeeCampaigns } from '../api/feeApi';
import { getPayments, recordPayment } from '../api/paymentApi';
import { getApartmentsOrFallback } from '../api/residencyApi';
import ApartmentSelect from '../components/ApartmentSelect';
import EnumTag from '../components/EnumTag';
import PageHeader from '../components/PageHeader';
import PaymentFormModal from '../components/PaymentFormModal';
import { FEE_CATEGORY, PAYMENT_STATUS, toOptions } from '../utils/enums';
import { formatCurrency, formatDateTime } from '../utils/format';
import { byDate, byEnumLabel, byNumber, byText, matchesSearch } from '../utils/table';

const sumBy = (list, key) => list.reduce((sum, item) => sum + Number(item[key] || 0), 0);
const remainingOf = (p) => Math.max(Number(p.amountDue) - Number(p.amountPaid), 0);
const periodOf = (c) =>
    c.billingMonth ? `${String(c.billingMonth).padStart(2, '0')}/${c.billingYear}` : `Năm ${c.billingYear}`;
const byNewest = (a, b) => b.billingYear - a.billingYear || (b.billingMonth ?? 0) - (a.billingMonth ?? 0) || b.id - a.id;

/** Cột "lần thu gần nhất": backend chỉ giữ thông tin lượt nộp mới nhất của mỗi căn–đợt. */
const lastPaymentColumn = {
    title: 'Lần thu gần nhất',
    key: 'last',
    width: 200,
    sorter: byDate('paymentDate'),
    render: (_, p) =>
        p.paymentDate ? (
            <div>
                <div>{formatDateTime(p.paymentDate)}</div>
                <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                    {p.payerName} nộp{p.collectedByName ? `, ${p.collectedByName} thu` : ''}
                </Typography.Text>
            </div>
        ) : (
            <Typography.Text type="secondary">Chưa thu</Typography.Text>
        ),
};

const statusColumn = {
    title: 'Trạng thái',
    dataIndex: 'status',
    width: 130,
    sorter: byEnumLabel('status', PAYMENT_STATUS),
    render: (v) => <EnumTag map={PAYMENT_STATUS} value={v} />,
};

const noteColumn = {
    title: 'Ghi chú',
    dataIndex: 'note',
    width: 160,
    sorter: byText('note'),
    ellipsis: { showTitle: false },
    render: (note) => (note ? <Tooltip title={note}>{note}</Tooltip> : null),
};

/**
 * Thu phí & đóng góp (Luồng 4). Chỉ ACCOUNTANT.
 * Mỗi dòng là tổng hợp của một căn trong một đợt thu: backend cộng dồn các lượt nộp,
 * chưa có API lịch sử / huỷ từng lượt nên trang không có phiếu thu riêng cho từng lần.
 */
export default function PaymentsPage() {
    const { message } = App.useApp();
    const [campaigns, setCampaigns] = useState([]);
    const [apartments, setApartments] = useState([]);

    // Tab "Theo đợt thu"
    const [campaignId, setCampaignId] = useState();
    const [status, setStatus] = useState();
    const [codeSearch, setCodeSearch] = useState('');
    const [campaignPayments, setCampaignPayments] = useState([]);

    // Tab "Theo căn hộ"
    const [apartmentId, setApartmentId] = useState();
    const [apartmentPayments, setApartmentPayments] = useState([]);

    const [loading, setLoading] = useState(false);
    const [modal, setModal] = useState(null); // { campaign, payment | null }

    const campaign = campaigns.find((c) => c.id === campaignId);
    const isVoluntary = campaign?.feeCategory === 'TU_NGUYEN';
    const campaignById = useMemo(() => new Map(campaigns.map((c) => [c.id, c])), [campaigns]);

    // Mở sẵn đợt thu khi vào từ thông báo đợt sắp hết hạn: /payments?campaignId=
    const [searchParams] = useSearchParams();
    const queryCampaignId = Number(searchParams.get('campaignId')) || undefined;
    useEffect(() => {
        if (queryCampaignId) setCampaignId(queryCampaignId);
    }, [queryCampaignId]);

    useEffect(() => {
        getFeeCampaigns()
            .then((list) => {
                const sorted = [...list].sort(byNewest);
                setCampaigns(sorted);
                setCampaignId((current) => current ?? sorted[0]?.id);
            })
            .catch((error) => message.error(getErrorMessage(error, 'Không tải được danh sách đợt thu')));

        // ADMIN không xem được /apartments (403): lấy danh sách căn từ các dòng công nợ đã có.
        getApartmentsOrFallback(() =>
            getPayments().then((list) => list.map((p) => ({ id: p.apartmentId, apartmentCode: p.apartmentCode })))
        )
            .then(setApartments)
            .catch(() => {});
    }, [message]);

    const loadCampaignPayments = useCallback(async () => {
        if (!campaignId) return;
        setLoading(true);
        try {
            setCampaignPayments(await getPayments({ campaignId, status }));
        } catch (error) {
            message.error(getErrorMessage(error, 'Không tải được công nợ của đợt thu'));
        } finally {
            setLoading(false);
        }
    }, [campaignId, status, message]);

    const loadApartmentPayments = useCallback(async () => {
        if (!apartmentId) return;
        setLoading(true);
        try {
            setApartmentPayments(await getPayments({ apartmentId }));
        } catch (error) {
            message.error(getErrorMessage(error, 'Không tải được công nợ của căn hộ'));
        } finally {
            setLoading(false);
        }
    }, [apartmentId, message]);

    useEffect(() => {
        loadCampaignPayments();
    }, [loadCampaignPayments]);

    useEffect(() => {
        loadApartmentPayments();
    }, [loadApartmentPayments]);

    const filteredCampaignPayments = useMemo(
        () =>
            campaignPayments
                .filter((p) => matchesSearch(codeSearch, p.apartmentCode, p.payerName, p.note))
                .sort(byText('apartmentCode')),
        [campaignPayments, codeSearch]
    );

    const handleSubmit = async (values) => {
        const saved = await recordPayment(values);
        message.success(
            `Đã ghi nhận ${formatCurrency(values.amountPaid)} cho căn ${saved.apartmentCode}` +
                (saved.status === 'NOP_MOT_PHAN' ? `, còn thiếu ${formatCurrency(remainingOf(saved))}` : '')
        );
        setModal(null);
        loadCampaignPayments();
        loadApartmentPayments();
    };

    const payButton = (p, c) => {
        if (!c) return null;
        const voluntary = c.feeCategory === 'TU_NGUYEN';
        if (!voluntary && p.status === 'DA_NOP') return null;
        return (
            <Button
                type={voluntary ? 'default' : 'primary'}
                size="small"
                icon={voluntary ? <HeartOutlined /> : <DollarOutlined />}
                onClick={() => setModal({ campaign: c, payment: p })}
            >
                {voluntary ? 'Đóng góp thêm' : 'Thu phí'}
            </Button>
        );
    };

    const moneyColumns = (voluntary) => [
        ...(voluntary
            ? []
            : [
                  {
                      title: 'Phải nộp',
                      dataIndex: 'amountDue',
                      width: 130,
                      align: 'right',
                      sorter: byNumber('amountDue'),
                      render: formatCurrency,
                  },
              ]),
        {
            title: voluntary ? 'Đã đóng góp' : 'Đã nộp',
            dataIndex: 'amountPaid',
            width: 140,
            align: 'right',
            sorter: byNumber('amountPaid'),
            render: formatCurrency,
        },
        ...(voluntary
            ? []
            : [
                  {
                      title: 'Còn thiếu',
                      key: 'remaining',
                      width: 130,
                      align: 'right',
                      sorter: byNumber(remainingOf),
                      render: (_, p) => {
                          const rem = remainingOf(p);
                          return <Typography.Text type={rem > 0 ? 'danger' : 'success'}>{formatCurrency(rem)}</Typography.Text>;
                      },
                  },
              ]),
    ];

    // ---------- Tab theo đợt thu ----------

    const totalDue = sumBy(campaignPayments, 'amountDue');
    const totalPaid = sumBy(campaignPayments, 'amountPaid');
    const doneCount = campaignPayments.filter((p) => p.status === 'DA_NOP').length;

    const campaignTab = (
        <>
            <Space wrap style={{ marginBottom: 16 }}>
                <Select
                    value={campaignId}
                    onChange={(id) => {
                        setCampaignId(id);
                        setStatus(undefined);
                    }}
                    showSearch={{ optionFilterProp: 'label' }}
                    placeholder="Chọn đợt thu"
                    style={{ width: 340 }}
                    options={campaigns.map((c) => ({ value: c.id, label: `${c.title} (${periodOf(c)})` }))}
                />
                {!isVoluntary && (
                    <Select
                        placeholder="Trạng thái"
                        allowClear
                        value={status}
                        onChange={setStatus}
                        options={toOptions(PAYMENT_STATUS)}
                        style={{ width: 160 }}
                    />
                )}
                <Input
                    placeholder="Tìm mã căn, người nộp, ghi chú..."
                    prefix={<SearchOutlined />}
                    allowClear
                    value={codeSearch}
                    onChange={(e) => setCodeSearch(e.target.value)}
                    style={{ width: 260 }}
                />
                <Button icon={<ReloadOutlined />} onClick={loadCampaignPayments} />
                {isVoluntary && (
                    <Button type="primary" icon={<HeartOutlined />} onClick={() => setModal({ campaign, payment: null })}>
                        Ghi nhận đóng góp
                    </Button>
                )}
            </Space>

            {campaign && (
                <Row gutter={16} style={{ marginBottom: 16 }}>
                    <Col xs={24} sm={6}>
                        <Card size="small">
                            <Statistic title="Nhóm phí" valueRender={() => <EnumTag map={FEE_CATEGORY} value={campaign.feeCategory} />} />
                        </Card>
                    </Col>
                    {!isVoluntary && (
                        <Col xs={24} sm={6}>
                            <Card size="small">
                                <Statistic title="Tổng phải thu" value={totalDue} formatter={formatCurrency} />
                            </Card>
                        </Col>
                    )}
                    <Col xs={24} sm={6}>
                        <Card size="small">
                            <Statistic
                                title={isVoluntary ? 'Tổng đóng góp' : 'Đã thu'}
                                value={totalPaid}
                                formatter={formatCurrency}
                                styles={{ content: { color: '#3f8600' } }}
                            />
                        </Card>
                    </Col>
                    <Col xs={24} sm={6}>
                        <Card size="small">
                            {isVoluntary ? (
                                <Statistic title="Số hộ đã đóng góp" value={campaignPayments.length} />
                            ) : (
                                <Statistic title="Căn đã nộp đủ" value={doneCount} suffix={`/ ${campaignPayments.length}`} />
                            )}
                        </Card>
                    </Col>
                </Row>
            )}
            {status && (
                <Typography.Paragraph type="secondary">Số liệu tổng đang tính theo bộ lọc trạng thái.</Typography.Paragraph>
            )}

            <Table
                rowKey="id"
                loading={loading}
                dataSource={filteredCampaignPayments}
                pagination={{ pageSize: 10, hideOnSinglePage: true }}
                scroll={{ x: 1000 }}
                locale={{
                    emptyText: (
                        <Empty
                            description={
                                isVoluntary
                                    ? 'Chưa có hộ nào đóng góp'
                                    : 'Chưa có công nợ. Sinh công nợ cho đợt này ở trang Đợt thu.'
                            }
                        />
                    ),
                }}
                columns={[
                    {
                        title: 'Căn hộ',
                        dataIndex: 'apartmentCode',
                        width: 110,
                        sorter: byText('apartmentCode'),
                        render: (v) => <Typography.Text strong>{v}</Typography.Text>,
                    },
                    ...moneyColumns(isVoluntary),
                    statusColumn,
                    lastPaymentColumn,
                    noteColumn,
                    { title: 'Thao tác', key: 'action', width: 140, fixed: 'right', render: (_, p) => payButton(p, campaign) },
                ]}
            />
        </>
    );

    // ---------- Tab theo căn hộ ----------

    const apartmentDebt = apartmentPayments
        .filter((p) => campaignById.get(p.campaignId)?.feeCategory !== 'TU_NGUYEN')
        .reduce((sum, p) => sum + remainingOf(p), 0);

    const apartmentTab = (
        <>
            <Space wrap style={{ marginBottom: 16 }}>
                <Typography.Text>Căn hộ:</Typography.Text>
                <ApartmentSelect apartments={apartments} value={apartmentId} onChange={setApartmentId} style={{ width: 280 }} />
                {apartmentId && (
                    <Typography.Text>
                        Tổng còn nợ:{' '}
                        <Typography.Text strong type={apartmentDebt > 0 ? 'danger' : 'success'}>
                            {formatCurrency(apartmentDebt)}
                        </Typography.Text>
                    </Typography.Text>
                )}
            </Space>
            {apartmentId ? (
                <Table
                    rowKey="id"
                    loading={loading}
                    dataSource={[...apartmentPayments].sort(
                        (a, b) => byNewest(campaignById.get(a.campaignId) ?? a, campaignById.get(b.campaignId) ?? b)
                    )}
                    pagination={{ pageSize: 10, hideOnSinglePage: true }}
                    scroll={{ x: 1000 }}
                    locale={{ emptyText: 'Căn hộ chưa có khoản thu nào' }}
                    columns={[
                        {
                            title: 'Đợt thu',
                            dataIndex: 'campaignTitle',
                            sorter: byText('campaignTitle'),
                            render: (title, p) => {
                                const c = campaignById.get(p.campaignId);
                                return (
                                    <div>
                                        <Typography.Text strong>{title}</Typography.Text>
                                        {c && (
                                            <div>
                                                <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                                                    Kỳ {periodOf(c)} · {FEE_CATEGORY[c.feeCategory]?.label}
                                                </Typography.Text>
                                            </div>
                                        )}
                                    </div>
                                );
                            },
                        },
                        ...moneyColumns(false),
                        statusColumn,
                        lastPaymentColumn,
                        {
                            title: 'Thao tác',
                            key: 'action',
                            width: 140,
                            fixed: 'right',
                            render: (_, p) => payButton(p, campaignById.get(p.campaignId)),
                        },
                    ]}
                />
            ) : (
                <Empty description="Chọn căn hộ để xem các khoản phải nộp" />
            )}
        </>
    );

    return (
        <>
            <PageHeader title="Thu phí & Đóng góp" />
            <Card>
                <Tabs
                    items={[
                        { key: 'campaign', label: 'Theo đợt thu', children: campaignTab },
                        { key: 'apartment', label: 'Theo căn hộ', children: apartmentTab },
                    ]}
                />
            </Card>

            <PaymentFormModal
                open={Boolean(modal)}
                campaign={modal?.campaign}
                payment={modal?.payment}
                apartments={apartments}
                onCancel={() => setModal(null)}
                onSubmit={handleSubmit}
            />
        </>
    );
}
