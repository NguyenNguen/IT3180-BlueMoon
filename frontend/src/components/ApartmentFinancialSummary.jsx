import { App, Card, Col, Empty, Row, Spin, Statistic, Table, Tabs, Typography } from 'antd';
import { useEffect, useState } from 'react';
import { getErrorMessage } from '../api/axiosClient';
import { getApartmentFinancialSummary } from '../api/statisticApi';
import { FEE_CATEGORY, PAYMENT_STATUS, UTILITY_TYPE } from '../utils/enums';
import { formatCurrency, formatDate, formatDateTime } from '../utils/format';
import EnumTag from './EnumTag';

const periodText = (month, year) => (month ? `${String(month).padStart(2, '0')}/${year}` : year ?? '');

/**
 * Tổng hợp tài chính của một căn qua mọi kỳ (GET /statistics/apartments/{id}):
 * công nợ phí bắt buộc + gửi xe chưa tất toán, hoá đơn tiện ích chưa nộp, đóng góp tự nguyện, số xe đang gửi.
 * Dùng trong drawer chi tiết căn (Căn hộ) và popup tra cứu ở Tổng quan.
 */
export default function ApartmentFinancialSummary({ apartmentId }) {
    const { message } = App.useApp();
    const [summary, setSummary] = useState(null);
    const [loading, setLoading] = useState(false);

    useEffect(() => {
        if (!apartmentId) return;
        setLoading(true);
        setSummary(null);
        getApartmentFinancialSummary(apartmentId)
            .then(setSummary)
            .catch((error) => message.error(getErrorMessage(error, 'Không tải được tổng hợp tài chính của căn')))
            .finally(() => setLoading(false));
    }, [apartmentId, message]);

    if (!summary) return loading ? <Spin style={{ display: 'block', margin: '32px auto' }} /> : <Empty />;

    return (
        <Spin spinning={loading}>
            <Row gutter={[12, 12]} style={{ marginBottom: 16 }}>
                <Col xs={12} md={6}>
                    <Card size="small">
                        <Statistic
                            title="Nợ phí"
                            value={summary.totalFeeDebt}
                            formatter={formatCurrency}
                            styles={{ content: { color: Number(summary.totalFeeDebt) > 0 ? '#cf1322' : undefined, fontSize: 18 } }}
                        />
                    </Card>
                </Col>
                <Col xs={12} md={6}>
                    <Card size="small">
                        <Statistic
                            title="Nợ điện, nước, internet"
                            value={summary.totalUtilityDebt}
                            formatter={formatCurrency}
                            styles={{ content: { color: Number(summary.totalUtilityDebt) > 0 ? '#cf1322' : undefined, fontSize: 18 } }}
                        />
                    </Card>
                </Col>
                <Col xs={12} md={6}>
                    <Card size="small">
                        <Statistic
                            title="Đã đóng góp"
                            value={summary.totalVoluntaryContributed}
                            formatter={formatCurrency}
                            styles={{ content: { color: '#3f8600', fontSize: 18 } }}
                        />
                    </Card>
                </Col>
                <Col xs={12} md={6}>
                    <Card size="small">
                        <Statistic
                            title="Xe đang gửi"
                            value={`${summary.activeMotorbikeCount} xe máy · ${summary.activeCarCount} ô tô`}
                            styles={{ content: { fontSize: 16 } }}
                        />
                    </Card>
                </Col>
            </Row>

            <Tabs
                size="small"
                items={[
                    {
                        key: 'fees',
                        label: `Phí còn nợ (${summary.unpaidFees.length})`,
                        children: (
                            <Table
                                rowKey="paymentId"
                                size="small"
                                pagination={false}
                                dataSource={summary.unpaidFees}
                                locale={{ emptyText: 'Không còn khoản phí nào chưa nộp đủ' }}
                                columns={[
                                    { title: 'Đợt thu', dataIndex: 'campaignTitle' },
                                    { title: 'Nhóm', dataIndex: 'feeCategory', width: 100, render: (v) => <EnumTag map={FEE_CATEGORY} value={v} /> },
                                    { title: 'Hạn nộp', dataIndex: 'dueDate', width: 110, render: formatDate },
                                    { title: 'Phải nộp', dataIndex: 'amountDue', align: 'right', render: formatCurrency },
                                    {
                                        title: 'Còn nợ',
                                        dataIndex: 'amountRemaining',
                                        align: 'right',
                                        render: (v) => <Typography.Text type="danger">{formatCurrency(v)}</Typography.Text>,
                                    },
                                    { title: 'Trạng thái', dataIndex: 'status', width: 120, render: (v) => <EnumTag map={PAYMENT_STATUS} value={v} /> },
                                ]}
                            />
                        ),
                    },
                    {
                        key: 'utilities',
                        label: `Hoá đơn chưa nộp (${summary.unpaidUtilities.length})`,
                        children: (
                            <Table
                                rowKey="id"
                                size="small"
                                pagination={false}
                                dataSource={summary.unpaidUtilities}
                                locale={{ emptyText: 'Không có hoá đơn nào chưa nộp' }}
                                columns={[
                                    { title: 'Dịch vụ', dataIndex: 'utilityType', render: (v) => <EnumTag map={UTILITY_TYPE} value={v} /> },
                                    { title: 'Kỳ', key: 'period', render: (_, b) => periodText(b.billingMonth, b.billingYear) },
                                    { title: 'Số tiền', dataIndex: 'amount', align: 'right', render: formatCurrency },
                                ]}
                            />
                        ),
                    },
                    {
                        key: 'contributions',
                        label: `Đóng góp (${summary.voluntaryContributions.length})`,
                        children: (
                            <Table
                                rowKey="paymentId"
                                size="small"
                                pagination={false}
                                dataSource={summary.voluntaryContributions}
                                locale={{ emptyText: 'Chưa đóng góp đợt nào' }}
                                columns={[
                                    { title: 'Người nộp', dataIndex: 'payerName' },
                                    { title: 'Thời gian', dataIndex: 'paymentDate', render: formatDateTime },
                                    { title: 'Số tiền', dataIndex: 'amountPaid', align: 'right', render: formatCurrency },
                                ]}
                            />
                        ),
                    },
                ]}
            />
        </Spin>
    );
}
