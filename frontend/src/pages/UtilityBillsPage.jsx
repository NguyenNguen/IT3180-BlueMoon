import { CheckOutlined, DeleteOutlined, EditOutlined, PlusOutlined, ReloadOutlined, SearchOutlined, TableOutlined } from '@ant-design/icons';
import { App, Button, Card, Col, DatePicker, Input, Popconfirm, Row, Select, Space, Statistic, Table, Typography } from 'antd';
import dayjs from 'dayjs';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { getErrorMessage } from '../api/axiosClient';
import { getApartmentsOrFallback } from '../api/residencyApi';
import {
    createUtilityBill,
    createUtilityBillsBatch,
    deleteUtilityBill,
    getUtilityBills,
    payUtilityBill,
    updateUtilityBill,
} from '../api/utilityBillApi';
import ApartmentSelect from '../components/ApartmentSelect';
import EnumTag from '../components/EnumTag';
import PageHeader from '../components/PageHeader';
import UtilityBillBatchModal from '../components/UtilityBillBatchModal';
import UtilityBillFormModal from '../components/UtilityBillFormModal';
import { hasRole } from '../utils/auth';
import { MONTH_FORMAT } from '../utils/date';
import { UTILITY_STATUS, UTILITY_TYPE, toOptions } from '../utils/enums';
import { formatCurrency, formatDateTime } from '../utils/format';
import { byDate, byEnumLabel, byNumber, byText, matchesSearch } from '../utils/table';

const sumBy = (list) => list.reduce((sum, b) => sum + Number(b.amount || 0), 0);
const TYPE_ORDER = Object.keys(UTILITY_TYPE);
const byPeriod = (a, b) => a.billingYear - b.billingYear || a.billingMonth - b.billingMonth;

/**
 * Thu hộ điện, nước, internet (Luồng 5). Xem / thêm / sửa / ghi nhận đã nộp / xoá: chỉ ACCOUNTANT.
 * Hoá đơn đã nộp không sửa / xoá được.
 */
export default function UtilityBillsPage() {
    const { message } = App.useApp();
    const canDelete = hasRole(['ACCOUNTANT']);

    const [bills, setBills] = useState([]);
    const [apartments, setApartments] = useState([]);
    const [loading, setLoading] = useState(false);
    const [period, setPeriod] = useState(dayjs().startOf('month'));
    const [filters, setFilters] = useState({});
    const [search, setSearch] = useState('');
    const [modal, setModal] = useState(null); // { bill } | 'batch' | null

    const load = useCallback(async () => {
        setLoading(true);
        try {
            setBills(
                await getUtilityBills({
                    ...filters,
                    month: period ? period.month() + 1 : undefined,
                    year: period ? period.year() : undefined,
                })
            );
        } catch (error) {
            message.error(getErrorMessage(error, 'Không tải được danh sách hoá đơn'));
        } finally {
            setLoading(false);
        }
    }, [filters, period, message]);

    useEffect(() => {
        load();
    }, [load]);

    useEffect(() => {
        getApartmentsOrFallback(() =>
            getUtilityBills().then((list) => list.map((b) => ({ id: b.apartmentId, apartmentCode: b.apartmentCode, ownerName: b.ownerName })))
        )
            .then(setApartments)
            .catch((error) => message.error(getErrorMessage(error, 'Không tải được danh sách căn hộ')));
    }, [message]);

    const setFilter = (key) => (value) => setFilters((prev) => ({ ...prev, [key]: value || undefined }));

    // Mặc định: kỳ mới nhất trước, rồi theo mã căn và loại dịch vụ; bấm tiêu đề cột để sắp xếp khác.
    const sorted = useMemo(
        () =>
            bills
                .filter((b) => matchesSearch(search, b.apartmentCode, b.ownerName))
                .sort(
                    (a, b) =>
                        byPeriod(b, a) ||
                        byText('apartmentCode')(a, b) ||
                        TYPE_ORDER.indexOf(a.utilityType) - TYPE_ORDER.indexOf(b.utilityType)
                ),
        [bills, search]
    );

    const paid = bills.filter((b) => b.status === 'DA_NOP');
    const unpaid = bills.filter((b) => b.status !== 'DA_NOP');

    const handleSubmit = async (values) => {
        const editing = modal?.bill;
        const saved = editing ? await updateUtilityBill(editing.id, values) : await createUtilityBill(values);
        message.success(`${editing ? 'Đã cập nhật' : 'Đã thêm'} hoá đơn ${UTILITY_TYPE[saved.utilityType].label.toLowerCase()} căn ${saved.apartmentCode}`);
        setModal(null);
        load();
    };

    const handleBatch = async (list) => {
        const created = await createUtilityBillsBatch(list);
        message.success(`Đã thêm ${created.length} hoá đơn`);
        setModal(null);
        load();
    };

    const runAction = async (action, successText) => {
        try {
            await action();
            message.success(successText);
            load();
        } catch (error) {
            message.error(getErrorMessage(error));
        }
    };

    const columns = [
        {
            title: 'Căn hộ',
            dataIndex: 'apartmentCode',
            width: 170,
            sorter: byText('apartmentCode'),
            render: (code, b) => (
                <div>
                    <Typography.Text strong>{code}</Typography.Text>
                    {b.ownerName && (
                        <div>
                            <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                                {b.ownerName}
                            </Typography.Text>
                        </div>
                    )}
                </div>
            ),
        },
        {
            title: 'Dịch vụ',
            dataIndex: 'utilityType',
            width: 120,
            sorter: byEnumLabel('utilityType', UTILITY_TYPE),
            render: (v) => <EnumTag map={UTILITY_TYPE} value={v} />,
        },
        {
            title: 'Kỳ',
            key: 'period',
            width: 100,
            sorter: byPeriod,
            render: (_, b) => `${String(b.billingMonth).padStart(2, '0')}/${b.billingYear}`,
        },
        { title: 'Số tiền', dataIndex: 'amount', width: 140, align: 'right', sorter: byNumber('amount'), render: formatCurrency },
        {
            title: 'Trạng thái',
            dataIndex: 'status',
            width: 120,
            sorter: byEnumLabel('status', UTILITY_STATUS),
            render: (v) => <EnumTag map={UTILITY_STATUS} value={v} />,
        },
        {
            title: 'Ngày nộp',
            dataIndex: 'paymentDate',
            width: 160,
            sorter: byDate('paymentDate'),
            render: (v) => formatDateTime(v) || '—',
        },
        {
            title: 'Thao tác',
            key: 'actions',
            width: 150,
            render: (_, b) =>
                b.status === 'DA_NOP' ? null : (
                    <Space size="small">
                        <Popconfirm
                            title={`Ghi nhận căn ${b.apartmentCode} đã nộp ${formatCurrency(b.amount)}?`}
                            onConfirm={() => runAction(() => payUtilityBill(b.id), `Đã ghi nhận căn ${b.apartmentCode} đã nộp`)}
                            okText="Đã nộp"
                            cancelText="Huỷ"
                        >
                            <Button type="text" icon={<CheckOutlined />} title="Ghi nhận đã nộp" style={{ color: '#3f8600' }} />
                        </Popconfirm>
                        <Button type="text" icon={<EditOutlined />} title="Sửa" onClick={() => setModal({ bill: b })} />
                        {canDelete && (
                            <Popconfirm
                                title="Xoá hoá đơn này?"
                                onConfirm={() => runAction(() => deleteUtilityBill(b.id), 'Đã xoá hoá đơn')}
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
                title="Thu hộ điện, nước, internet"
                extra={
                    <Space wrap>
                        <Button icon={<TableOutlined />} onClick={() => setModal('batch')}>
                            Nhập hàng loạt
                        </Button>
                        <Button type="primary" icon={<PlusOutlined />} onClick={() => setModal({ bill: null })}>
                            Thêm hoá đơn
                        </Button>
                    </Space>
                }
            />

            <Row gutter={16} style={{ marginBottom: 16 }}>
                <Col xs={24} sm={8}>
                    <Card size="small">
                        <Statistic title={`Tổng hoá đơn (${bills.length})`} value={sumBy(bills)} formatter={formatCurrency} />
                    </Card>
                </Col>
                <Col xs={24} sm={8}>
                    <Card size="small">
                        <Statistic
                            title={`Đã thu (${paid.length})`}
                            value={sumBy(paid)}
                            formatter={formatCurrency}
                            styles={{ content: { color: '#3f8600' } }}
                        />
                    </Card>
                </Col>
                <Col xs={24} sm={8}>
                    <Card size="small">
                        <Statistic
                            title={`Chưa thu (${unpaid.length})`}
                            value={sumBy(unpaid)}
                            formatter={formatCurrency}
                            styles={{ content: { color: '#cf1322' } }}
                        />
                    </Card>
                </Col>
            </Row>

            <Card>
                <Space wrap style={{ marginBottom: 16 }}>
                    <Input
                        placeholder="Tìm mã căn, chủ hộ..."
                        prefix={<SearchOutlined />}
                        allowClear
                        value={search}
                        onChange={(e) => setSearch(e.target.value)}
                        style={{ width: 220 }}
                    />
                    <DatePicker
                        picker="month"
                        format={MONTH_FORMAT}
                        value={period}
                        onChange={setPeriod}
                        placeholder="Mọi kỳ"
                        style={{ width: 130 }}
                    />
                    <Select
                        placeholder="Dịch vụ"
                        allowClear
                        value={filters.utilityType}
                        onChange={setFilter('utilityType')}
                        options={toOptions(UTILITY_TYPE)}
                        style={{ width: 130 }}
                    />
                    <Select
                        placeholder="Trạng thái"
                        allowClear
                        value={filters.status}
                        onChange={setFilter('status')}
                        options={toOptions(UTILITY_STATUS)}
                        style={{ width: 130 }}
                    />
                    <ApartmentSelect
                        apartments={apartments}
                        allowClear
                        placeholder="Căn hộ"
                        value={filters.apartmentId}
                        onChange={setFilter('apartmentId')}
                        style={{ width: 220 }}
                    />
                    <Button icon={<ReloadOutlined />} onClick={load} />
                </Space>

                <Table
                    rowKey="id"
                    loading={loading}
                    dataSource={sorted}
                    columns={columns}
                    pagination={{ pageSize: 10, showTotal: (total) => `${total} hoá đơn`, hideOnSinglePage: true }}
                    scroll={{ x: 900 }}
                />
            </Card>

            <UtilityBillFormModal
                open={Boolean(modal) && modal !== 'batch'}
                bill={modal?.bill ?? null}
                apartments={apartments}
                onCancel={() => setModal(null)}
                onSubmit={handleSubmit}
            />

            <UtilityBillBatchModal
                open={modal === 'batch'}
                apartments={apartments}
                onCancel={() => setModal(null)}
                onSubmit={handleBatch}
            />
        </>
    );
}
