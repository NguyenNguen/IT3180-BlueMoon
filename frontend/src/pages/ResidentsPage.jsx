import { EditOutlined, EyeOutlined, PlusOutlined, SearchOutlined, SwapOutlined } from '@ant-design/icons';
import { App, Button, Card, Descriptions, Drawer, Empty, Input, Space, Spin, Table, Tabs, Typography } from 'antd';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { getErrorMessage } from '../api/axiosClient';
import {
    createResident,
    getAllApartments,
    getApartmentEvents,
    getResidentDetails,
    getAllResidents,
    getResidentEvents,
    recordResidencyEvent,
    updateResidentDetails,
} from '../api/residencyApi';
import ApartmentSelect from '../components/ApartmentSelect';
import EnumTag from '../components/EnumTag';
import PageHeader from '../components/PageHeader';
import ResidencyEventFormModal from '../components/ResidencyEventFormModal';
import ResidencyEventTable from '../components/ResidencyEventTable';
import ResidentFormModal from '../components/ResidentFormModal';
import { hasRole } from '../utils/auth';
import { GENDER, RESIDENCY_STATUS } from '../utils/enums';
import { formatDate } from '../utils/format';
import { byDate, byText, matchesSearch } from '../utils/table';

const PAGE_SIZE = 10;
const isClosed = (details) => details?.residencyStatus === 'DA_KHAI_TU';

/** Hồ sơ chi tiết một cư dân (GET /residents/{id}/details) và lịch sử biến động của người đó. */
function ResidentDetailDrawer({ open, details, loading, reloadKey, apartmentCodes, onClose, onEdit, onRecordEvent }) {
    const fetchEvents = useCallback((params) => getResidentEvents(details.id, params), [details]);

    return (
        <Drawer
            title={details?.fullName ?? 'Hồ sơ cư dân'}
            open={open}
            onClose={onClose}
            size="large"
            extra={
                details && (
                    <Space>
                        <Button icon={<EditOutlined />} onClick={onEdit}>
                            Sửa hồ sơ
                        </Button>
                        {!isClosed(details) && (
                            <Button type="primary" icon={<SwapOutlined />} onClick={onRecordEvent}>
                                Ghi biến động
                            </Button>
                        )}
                    </Space>
                )
            }
        >
            {loading && !details ? (
                <Spin />
            ) : (
                details && (
                    <>
                        <Descriptions
                            bordered
                            size="small"
                            column={2}
                            style={{ marginBottom: 20 }}
                            items={[
                                { key: 'status', label: 'Cư trú', children: <EnumTag map={RESIDENCY_STATUS} value={details.residencyStatus} /> },
                                {
                                    key: 'apartment',
                                    label: details.moveOutDate ? 'Căn cuối cùng' : 'Căn hộ',
                                    children: apartmentCodes.get(details.apartmentId) ?? `#${details.apartmentId}`,
                                },
                                { key: 'dob', label: 'Ngày sinh', children: formatDate(details.dateOfBirth) || '—' },
                                { key: 'gender', label: 'Giới tính', children: GENDER[details.gender]?.label ?? '—' },
                                { key: 'cccd', label: 'CCCD', children: details.cccd || '—' },
                                { key: 'phone', label: 'Điện thoại', children: details.phone || '—' },
                                { key: 'relation', label: 'Quan hệ với chủ hộ', children: details.relationshipToOwner || '—' },
                                {
                                    key: 'dates',
                                    label: 'Thời gian cư trú',
                                    children: `${formatDate(details.moveInDate) || '?'} → ${formatDate(details.moveOutDate) || 'nay'}`,
                                },
                            ]}
                        />
                        <Typography.Title level={5}>Lịch sử biến động</Typography.Title>
                        <ResidencyEventTable fetchPage={fetchEvents} reloadKey={reloadKey} apartmentCodes={apartmentCodes} />
                    </>
                )
            )}
        </Drawer>
    );
}

/**
 * Quản lý nhân khẩu (Luồng 2). MANAGER toàn quyền; ACCOUNTANT chỉ xem bản rút gọn (họ tên cư dân,
 * biến động tóm tắt), không mở được hồ sơ chi tiết. Backend lấy danh sách cư dân theo từng căn,
 * nên trang chọn căn trước (có thể mở sẵn bằng /residents?apartmentId=...).
 * Backend không có API xoá hồ sơ: người rời đi được ghi biến động "Chuyển đi" / "Khai tử".
 */
export default function ResidentsPage() {
    const { message } = App.useApp();
    const canEdit = hasRole(['MANAGER']);
    const [searchParams, setSearchParams] = useSearchParams();
    const apartmentId = Number(searchParams.get('apartmentId')) || undefined;

    const [apartments, setApartments] = useState([]);
    const [residents, setResidents] = useState([]);
    const [search, setSearch] = useState('');
    const [loading, setLoading] = useState(false);
    const [reloadKey, setReloadKey] = useState(0);

    const [details, setDetails] = useState(null); // hồ sơ đang thao tác (ResidentDetailsResponse)
    const [detailsLoading, setDetailsLoading] = useState(false);
    const [drawerOpen, setDrawerOpen] = useState(false);
    const [modal, setModal] = useState(null); // 'create' | 'edit' | 'event' | null
    const [intakeKey, setIntakeKey] = useState(null);

    const apartmentCodes = useMemo(() => new Map(apartments.map((a) => [a.id, a.apartmentCode])), [apartments]);
    const residentNames = useMemo(() => new Map(residents.map((r) => [r.id, r.fullName])), [residents]);
    const filteredResidents = useMemo(
        () => residents.filter((r) => matchesSearch(search, r.fullName)).sort(byText('fullName')),
        [residents, search]
    );
    const selectedApartment = apartments.find((a) => a.id === apartmentId);

    useEffect(() => {
        getAllApartments()
            .then((list) => {
                setApartments(list);
                if (!apartmentId && list.length) setSearchParams({ apartmentId: list[0].id }, { replace: true });
            })
            .catch((error) => message.error(getErrorMessage(error, 'Không tải được danh sách căn hộ')));
    }, [message]); // eslint-disable-line react-hooks/exhaustive-deps

    const loadResidents = useCallback(async () => {
        if (!apartmentId) return;
        setLoading(true);
        try {
            setResidents(await getAllResidents(apartmentId));
        } catch (error) {
            message.error(getErrorMessage(error, 'Không tải được danh sách cư dân'));
        } finally {
            setLoading(false);
        }
    }, [apartmentId, message]);

    useEffect(() => {
        loadResidents();
    }, [loadResidents, reloadKey]);

    const selectApartment = (id) => {
        setSearch('');
        setSearchParams({ apartmentId: id });
    };

    /** Tải hồ sơ chi tiết (có CCCD) theo ID; không truyền nextModal thì mở ngăn hồ sơ, có thì mở thẳng popup. */
    const openDetails = async (residentId, nextModal = null) => {
        if (!nextModal) {
            setDetails(null);
            setDrawerOpen(true);
        }
        setDetailsLoading(true);
        try {
            const data = await getResidentDetails(residentId);
            setDetails(data);
            setModal(nextModal);
        } catch (error) {
            if (!nextModal) setDrawerOpen(false);
            message.error(getErrorMessage(error, 'Không tải được hồ sơ cư dân'));
        } finally {
            setDetailsLoading(false);
        }
    };

    const refreshAfterChange = async (residentId) => {
        setReloadKey((k) => k + 1);
        if (details?.id === residentId) setDetails(await getResidentDetails(residentId));
    };

    const openCreate = () => {
        // Mỗi lần tiếp nhận một người mới dùng UUID mới; giữ nguyên khi bấm lưu lại sau lỗi mạng.
        setIntakeKey(crypto.randomUUID());
        setModal('create');
    };

    const handleCreate = async (values) => {
        const saved = await createResident(values, intakeKey);
        message.success(`Đã tiếp nhận ${saved.fullName}`);
        setModal(null);
        if (saved.apartmentId !== apartmentId) selectApartment(saved.apartmentId);
        else setReloadKey((k) => k + 1);
    };

    const handleEdit = async (values) => {
        const saved = await updateResidentDetails(details.id, values);
        message.success(`Đã cập nhật hồ sơ ${saved.fullName}`);
        setModal(null);
        await refreshAfterChange(details.id);
    };

    const handleEvent = async (values) => {
        await recordResidencyEvent(details.id, values);
        message.success('Đã ghi nhận biến động cư trú');
        setModal(null);
        await refreshAfterChange(details.id);
    };

    const closeModal = () => setModal(null);
    const fetchApartmentEvents = useCallback((params) => getApartmentEvents(apartmentId, params), [apartmentId]);

    const columns = [
        {
            title: 'Họ và tên',
            dataIndex: 'fullName',
            sorter: byText('fullName'),
            render: (text, r) =>
                canEdit ? (
                    <Typography.Link strong onClick={() => openDetails(r.id)}>
                        {text}
                    </Typography.Link>
                ) : (
                    text
                ),
        },
        canEdit && {
            title: 'Ngày sinh',
            dataIndex: 'dateOfBirth',
            width: 140,
            sorter: byDate('dateOfBirth'),
            render: (v) => formatDate(v) || '—',
        },
        canEdit && {
            title: 'Thao tác',
            key: 'actions',
            width: 140,
            render: (_, r) => (
                <Space size="small">
                    <Button type="text" icon={<EyeOutlined />} title="Hồ sơ" onClick={() => openDetails(r.id)} />
                    <Button type="text" icon={<EditOutlined />} title="Sửa hồ sơ" onClick={() => openDetails(r.id, 'edit')} />
                    <Button type="text" icon={<SwapOutlined />} title="Ghi biến động" onClick={() => openDetails(r.id, 'event')} />
                </Space>
            ),
        },
    ].filter(Boolean);

    return (
        <>
            <PageHeader
                title={canEdit ? 'Quản lý nhân khẩu' : 'Nhân khẩu'}
                extra={
                    canEdit && (
                        <Button type="primary" icon={<PlusOutlined />} onClick={openCreate} disabled={!apartments.length}>
                            Tiếp nhận cư dân
                        </Button>
                    )
                }
            />

            <Card>
                <Space wrap style={{ marginBottom: 16 }}>
                    <Typography.Text>Căn hộ:</Typography.Text>
                    <ApartmentSelect apartments={apartments} value={apartmentId} onChange={selectApartment} style={{ width: 280 }} />
                    {selectedApartment && (
                        <Typography.Text type="secondary">
                            {canEdit && `Tầng ${selectedApartment.floor} · `}
                            {selectedApartment.areaM2} m²
                        </Typography.Text>
                    )}
                </Space>

                {apartmentId ? (
                    <Tabs
                        items={[
                            {
                                key: 'residents',
                                label: `Cư dân đang ghi nhận (${residents.length})`,
                                children: (
                                    <>
                                        <Input
                                            placeholder="Tìm theo tên cư dân..."
                                            prefix={<SearchOutlined />}
                                            allowClear
                                            value={search}
                                            onChange={(e) => setSearch(e.target.value)}
                                            style={{ width: 260, marginBottom: 16 }}
                                        />
                                        <Table
                                            rowKey="id"
                                            loading={loading}
                                            dataSource={filteredResidents}
                                            columns={columns}
                                            locale={{
                                                emptyText: search ? 'Không có cư dân phù hợp' : 'Căn này chưa có cư dân nào',
                                            }}
                                            pagination={{ pageSize: PAGE_SIZE, hideOnSinglePage: true }}
                                        />
                                    </>
                                ),
                            },
                            {
                                key: 'events',
                                label: 'Lịch sử biến động của căn',
                                children: (
                                    <>
                                        {canEdit && (
                                            <Typography.Paragraph type="secondary">
                                                Bấm vào tên để mở hồ sơ, kể cả người đã chuyển đi (để tiếp nhận lại).
                                            </Typography.Paragraph>
                                        )}
                                        <ResidencyEventTable
                                            fetchPage={fetchApartmentEvents}
                                            reloadKey={reloadKey}
                                            apartmentCodes={apartmentCodes}
                                            residentNames={residentNames}
                                            onResidentClick={canEdit ? (id) => openDetails(id) : undefined}
                                            brief={!canEdit}
                                        />
                                    </>
                                ),
                            },
                        ]}
                    />
                ) : (
                    <Empty description="Chọn một căn hộ để xem cư dân" />
                )}
            </Card>

            <ResidentDetailDrawer
                open={drawerOpen}
                details={details}
                loading={detailsLoading}
                reloadKey={reloadKey}
                apartmentCodes={apartmentCodes}
                onClose={() => setDrawerOpen(false)}
                onEdit={() => setModal('edit')}
                onRecordEvent={() => setModal('event')}
            />

            <ResidentFormModal
                open={modal === 'create' || modal === 'edit'}
                resident={modal === 'edit' ? details : null}
                apartments={apartments}
                defaultApartmentId={apartmentId}
                onCancel={closeModal}
                onSubmit={modal === 'edit' ? handleEdit : handleCreate}
            />

            <ResidencyEventFormModal
                open={modal === 'event'}
                resident={details}
                apartments={apartments}
                onCancel={closeModal}
                onSubmit={handleEvent}
            />
        </>
    );
}
