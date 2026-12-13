import { DownloadOutlined, EditOutlined, EyeOutlined, PlusOutlined, SearchOutlined, TeamOutlined } from '@ant-design/icons';
import { App, Button, Card, Descriptions, Drawer, Input, Space, Table, Tabs, Typography } from 'antd';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { getErrorMessage } from '../api/axiosClient';
import {
    createApartment,
    getAllApartments,
    getApartmentEvents,
    getResidents,
    updateApartment,
} from '../api/residencyApi';
import ApartmentFinancialSummary from '../components/ApartmentFinancialSummary';
import ApartmentFormModal from '../components/ApartmentFormModal';
import EnumTag from '../components/EnumTag';
import PageHeader from '../components/PageHeader';
import ResidencyEventTable from '../components/ResidencyEventTable';
import { hasRole } from '../utils/auth';
import { formatDate } from '../utils/format';
import { APARTMENT_STATUS, APARTMENT_TYPE } from '../utils/enums';
import { byEnumLabel, byNumber, byText, matchesSearch } from '../utils/table';

const PAGE_SIZE = 10;

const ownerText = (a) => (a.ownerName ? `${a.ownerName}${a.ownerPhone ? ` (${a.ownerPhone})` : ''}` : 'Chưa có');

/** Xuất các căn đang hiển thị ra file CSV (mở được bằng Excel). */
function exportCsv(apartments) {
    const headers = ['Mã căn', 'Tầng', 'Diện tích (m2)', 'Loại căn', 'Trạng thái', 'Chủ căn', 'SĐT chủ căn'];
    const rows = apartments.map((a) => [
        a.apartmentCode,
        a.floor,
        a.areaM2,
        APARTMENT_TYPE[a.apartmentType]?.label ?? a.apartmentType,
        APARTMENT_STATUS[a.status]?.label ?? a.status,
        a.ownerName ?? '',
        a.ownerPhone ?? '',
    ]);
    const csv = [headers, ...rows].map((row) => row.map((cell) => `"${String(cell ?? '').replace(/"/g, '""')}"`).join(',')).join('\n');
    const url = URL.createObjectURL(new Blob(['﻿' + csv], { type: 'text/csv;charset=utf-8;' }));
    const link = Object.assign(document.createElement('a'), { href: url, download: 'danh-sach-can-ho-bluemoon.csv' });
    link.click();
    URL.revokeObjectURL(url);
}

/**
 * Chi tiết căn: thông tin căn, cư dân đang ghi nhận và lịch sử biến động của căn.
 * canEdit = false (ACCOUNTANT): backend chỉ trả bản rút gọn nên chỉ hiện diện tích, tên cư dân và biến động tóm tắt.
 */
function ApartmentDetailDrawer({ apartment, apartmentCodes, canEdit, onClose, onEdit }) {
    const { message } = App.useApp();
    const navigate = useNavigate();
    const [residents, setResidents] = useState({ items: [], totalElements: 0 });
    const [loading, setLoading] = useState(false);

    useEffect(() => {
        if (!apartment) return;
        setLoading(true);
        getResidents(apartment.id, { size: 100 })
            .then(setResidents)
            .catch((error) => message.error(getErrorMessage(error, 'Không tải được danh sách cư dân')))
            .finally(() => setLoading(false));
    }, [apartment, message]);

    const residentNames = useMemo(() => new Map(residents.items.map((r) => [r.id, r.fullName])), [residents]);
    const fetchEvents = useCallback((params) => getApartmentEvents(apartment.id, params), [apartment]);

    return (
        <Drawer
            title={`Căn hộ ${apartment?.apartmentCode ?? ''}`}
            open={Boolean(apartment)}
            onClose={onClose}
            size="large"
            extra={
                apartment && (
                    <Space>
                        {canEdit && (
                            <Button icon={<EditOutlined />} onClick={() => onEdit(apartment)}>
                                Sửa
                            </Button>
                        )}
                        <Button
                            type="primary"
                            icon={<TeamOutlined />}
                            onClick={() => navigate(`/residents?apartmentId=${apartment.id}`)}
                        >
                            {canEdit ? 'Quản lý nhân khẩu' : 'Xem nhân khẩu'}
                        </Button>
                    </Space>
                )
            }
        >
            {apartment && (
                <>
                    <Descriptions
                        bordered
                        size="small"
                        column={2}
                        style={{ marginBottom: 16 }}
                        items={
                            canEdit
                                ? [
                                      { key: 'floor', label: 'Tầng', children: apartment.floor },
                                      { key: 'area', label: 'Diện tích', children: `${apartment.areaM2} m²` },
                                      { key: 'type', label: 'Loại căn', children: <EnumTag map={APARTMENT_TYPE} value={apartment.apartmentType} /> },
                                      { key: 'status', label: 'Trạng thái', children: <EnumTag map={APARTMENT_STATUS} value={apartment.status} /> },
                                      { key: 'owner', label: 'Chủ căn', span: 2, children: ownerText(apartment) },
                                  ]
                                : [{ key: 'area', label: 'Diện tích', span: 2, children: `${apartment.areaM2} m²` }]
                        }
                    />
                    <Tabs
                        items={[
                            {
                                key: 'residents',
                                label: `Cư dân (${residents.totalElements})`,
                                children: (
                                    <Table
                                        rowKey="id"
                                        size="small"
                                        loading={loading}
                                        dataSource={residents.items}
                                        pagination={false}
                                        locale={{ emptyText: 'Chưa có cư dân nào được ghi nhận' }}
                                        columns={[
                                            { title: 'Họ và tên', dataIndex: 'fullName' },
                                            canEdit && { title: 'Ngày sinh', dataIndex: 'dateOfBirth', render: formatDate },
                                        ].filter(Boolean)}
                                    />
                                ),
                            },
                            {
                                key: 'events',
                                label: 'Lịch sử biến động',
                                children: (
                                    <ResidencyEventTable
                                        fetchPage={fetchEvents}
                                        apartmentCodes={apartmentCodes}
                                        residentNames={residentNames}
                                        brief={!canEdit}
                                    />
                                ),
                            },
                            {
                                key: 'finance',
                                label: 'Tài chính',
                                children: <ApartmentFinancialSummary apartmentId={apartment.id} />,
                            },
                        ]}
                    />
                </>
            )}
        </Drawer>
    );
}

/**
 * Quản lý căn hộ (Luồng 2). Xem / thêm / sửa: MANAGER. ACCOUNTANT chỉ xem bản rút gọn (mã căn, diện tích), ADMIN nhận 403.
 * Backend chưa có API xoá căn hộ.
 */
export default function ApartmentsPage() {
    const { message } = App.useApp();
    const canEdit = hasRole(['MANAGER']);
    const [apartments, setApartments] = useState([]);
    const [search, setSearch] = useState('');
    const [loading, setLoading] = useState(false);
    const [modal, setModal] = useState({ open: false, apartment: null });
    const [detail, setDetail] = useState(null);

    // Tải toàn bộ căn để sắp xếp / tìm kiếm trên cả danh sách, không chỉ trang đang xem.
    const load = useCallback(async () => {
        setLoading(true);
        try {
            setApartments(await getAllApartments());
        } catch (error) {
            message.error(getErrorMessage(error, 'Không tải được danh sách căn hộ'));
        } finally {
            setLoading(false);
        }
    }, [message]);

    useEffect(() => {
        load();
    }, [load]);

    const apartmentCodes = useMemo(() => new Map(apartments.map((a) => [a.id, a.apartmentCode])), [apartments]);
    const filtered = useMemo(
        () =>
            apartments
                .filter((a) => matchesSearch(search, a.apartmentCode, a.ownerName, a.ownerPhone))
                .sort(byText('apartmentCode')),
        [apartments, search]
    );

    const closeModal = () => setModal({ open: false, apartment: null });

    const handleSubmit = async (values) => {
        const editing = modal.apartment;
        const saved = editing ? await updateApartment(editing.id, values) : await createApartment(values);
        message.success(editing ? `Đã cập nhật căn hộ ${saved.apartmentCode}` : `Đã thêm căn hộ ${saved.apartmentCode}`);
        closeModal();
        if (detail?.id === saved.id) setDetail(saved);
        load();
    };

    const columns = [
        {
            title: 'Mã căn',
            dataIndex: 'apartmentCode',
            sorter: byText('apartmentCode'),
            render: (text, record) => (
                <Typography.Link strong onClick={() => setDetail(record)}>
                    {text}
                </Typography.Link>
            ),
        },
        canEdit && { title: 'Tầng', dataIndex: 'floor', width: 90, sorter: byNumber('floor') },
        { title: 'Diện tích', dataIndex: 'areaM2', width: 120, sorter: byNumber('areaM2'), render: (v) => `${v} m²` },
        canEdit && {
            title: 'Loại căn',
            dataIndex: 'apartmentType',
            width: 130,
            sorter: byEnumLabel('apartmentType', APARTMENT_TYPE),
            render: (v) => <EnumTag map={APARTMENT_TYPE} value={v} />,
        },
        canEdit && {
            title: 'Chủ căn',
            key: 'owner',
            sorter: byText('ownerName'),
            render: (_, a) =>
                a.ownerName ? (
                    <div>
                        <div>{a.ownerName}</div>
                        <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                            {a.ownerPhone}
                        </Typography.Text>
                    </div>
                ) : (
                    <Typography.Text type="secondary">Chưa có</Typography.Text>
                ),
        },
        canEdit && {
            title: 'Trạng thái',
            dataIndex: 'status',
            width: 130,
            sorter: byEnumLabel('status', APARTMENT_STATUS),
            render: (v) => <EnumTag map={APARTMENT_STATUS} value={v} />,
        },
        {
            title: 'Thao tác',
            key: 'actions',
            width: 100,
            render: (_, record) => (
                <Space size="small">
                    <Button type="text" icon={<EyeOutlined />} title="Chi tiết" onClick={() => setDetail(record)} />
                    {canEdit && (
                        <Button
                            type="text"
                            icon={<EditOutlined />}
                            title="Sửa"
                            onClick={() => setModal({ open: true, apartment: record })}
                        />
                    )}
                </Space>
            ),
        },
    ].filter(Boolean);

    return (
        <>
            <PageHeader
                title="Quản lý căn hộ"
                extra={
                    canEdit && (
                        <Space wrap>
                            <Button icon={<DownloadOutlined />} onClick={() => exportCsv(filtered)} disabled={!filtered.length}>
                                Xuất Excel
                            </Button>
                            <Button type="primary" icon={<PlusOutlined />} onClick={() => setModal({ open: true, apartment: null })}>
                                Thêm căn hộ
                            </Button>
                        </Space>
                    )
                }
            />

            <Card>
                <Input
                    placeholder={canEdit ? 'Tìm mã căn, chủ căn, SĐT...' : 'Tìm mã căn...'}
                    prefix={<SearchOutlined />}
                    allowClear
                    value={search}
                    onChange={(e) => setSearch(e.target.value)}
                    style={{ width: 300, marginBottom: 16 }}
                />
                <Table
                    rowKey="id"
                    loading={loading}
                    dataSource={filtered}
                    columns={columns}
                    scroll={canEdit ? { x: 900 } : undefined}
                    pagination={{ pageSize: PAGE_SIZE, showTotal: (total) => `${total} căn hộ`, hideOnSinglePage: true }}
                />
            </Card>

            <ApartmentFormModal open={modal.open} apartment={modal.apartment} onCancel={closeModal} onSubmit={handleSubmit} />

            <ApartmentDetailDrawer
                apartment={detail}
                apartmentCodes={apartmentCodes}
                canEdit={canEdit}
                onClose={() => setDetail(null)}
                onEdit={(apartment) => setModal({ open: true, apartment })}
            />
        </>
    );
}
