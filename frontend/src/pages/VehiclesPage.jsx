import { EditOutlined, PlusOutlined, ReloadOutlined, SearchOutlined, StopOutlined, UndoOutlined } from '@ant-design/icons';
import { App, Button, Card, Col, Input, Popconfirm, Row, Select, Space, Statistic, Table, Typography } from 'antd';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { getErrorMessage } from '../api/axiosClient';
import { getApartmentsOrFallback } from '../api/residencyApi';
import { createVehicle, deactivateVehicle, getVehicles, updateVehicle } from '../api/vehicleApi';
import ApartmentSelect from '../components/ApartmentSelect';
import EnumTag from '../components/EnumTag';
import PageHeader from '../components/PageHeader';
import VehicleFormModal from '../components/VehicleFormModal';
import { hasRole } from '../utils/auth';
import { VEHICLE_STATUS, VEHICLE_TYPE, toOptions } from '../utils/enums';
import { formatDate } from '../utils/format';
import { byDate, byEnumLabel, byText, matchesSearch } from '../utils/table';

/** Gửi lại đủ trường bắt buộc của PUT khi chỉ đổi trạng thái; bỏ registeredDate để giữ nguyên. */
const toUpdateRequest = (v, changes) => ({
    apartmentId: v.apartmentId,
    licensePlate: v.licensePlate,
    vehicleType: v.vehicleType,
    ownerName: v.ownerName,
    ...changes,
});

/**
 * Quản lý xe gửi (Luồng 5). Đăng ký / sửa / ngừng gửi: MANAGER. ACCOUNTANT chỉ xem; ADMIN không vào được.
 * Công nợ gửi xe của đợt thu = đơn giá × số xe đang gửi đúng loại (Luồng 3).
 */
export default function VehiclesPage() {
    const { message } = App.useApp();
    const canEdit = hasRole(['MANAGER']);

    const [vehicles, setVehicles] = useState([]);
    const [apartments, setApartments] = useState([]);
    const [loading, setLoading] = useState(false);
    const [filters, setFilters] = useState({ status: 'ACTIVE' });
    const [search, setSearch] = useState('');
    const [modal, setModal] = useState({ open: false, vehicle: null });

    const load = useCallback(async () => {
        setLoading(true);
        try {
            setVehicles(await getVehicles(filters));
        } catch (error) {
            message.error(getErrorMessage(error, 'Không tải được danh sách xe'));
        } finally {
            setLoading(false);
        }
    }, [filters, message]);

    useEffect(() => {
        load();
    }, [load]);

    useEffect(() => {
        getApartmentsOrFallback(() =>
            getVehicles().then((list) => list.map((v) => ({ id: v.apartmentId, apartmentCode: v.apartmentCode })))
        )
            .then(setApartments)
            .catch((error) => message.error(getErrorMessage(error, 'Không tải được danh sách căn hộ')));
    }, [message]);

    const setFilter = (key) => (value) => setFilters((prev) => ({ ...prev, [key]: value || undefined }));

    const stats = useMemo(() => {
        const active = vehicles.filter((v) => v.status === 'ACTIVE');
        return {
            active: active.length,
            motorbikes: active.filter((v) => v.vehicleType === 'XE_MAY').length,
            cars: active.filter((v) => v.vehicleType === 'O_TO').length,
        };
    }, [vehicles]);

    const filtered = useMemo(
        () =>
            vehicles
                .filter((v) => matchesSearch(search, v.licensePlate, v.ownerName, v.apartmentCode))
                .sort((a, b) => byText('apartmentCode')(a, b) || byText('licensePlate')(a, b)),
        [vehicles, search]
    );

    const closeModal = () => setModal({ open: false, vehicle: null });

    const handleSubmit = async (values) => {
        const editing = modal.vehicle;
        const saved = editing ? await updateVehicle(editing.id, values) : await createVehicle(values);
        message.success(editing ? `Đã cập nhật xe ${saved.licensePlate}` : `Đã đăng ký xe ${saved.licensePlate}`);
        closeModal();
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
            title: 'Biển số',
            dataIndex: 'licensePlate',
            sorter: byText('licensePlate'),
            render: (v) => <Typography.Text strong>{v}</Typography.Text>,
        },
        {
            title: 'Loại xe',
            dataIndex: 'vehicleType',
            width: 110,
            sorter: byEnumLabel('vehicleType', VEHICLE_TYPE),
            render: (v) => VEHICLE_TYPE[v]?.label ?? v,
        },
        { title: 'Căn hộ', dataIndex: 'apartmentCode', width: 110, sorter: byText('apartmentCode') },
        {
            title: 'Chủ xe',
            dataIndex: 'ownerName',
            sorter: byText('ownerName'),
            render: (v) => v || <Typography.Text type="secondary">—</Typography.Text>,
        },
        { title: 'Ngày đăng ký', dataIndex: 'registeredDate', width: 140, sorter: byDate('registeredDate'), render: formatDate },
        {
            title: 'Trạng thái',
            dataIndex: 'status',
            width: 130,
            sorter: byEnumLabel('status', VEHICLE_STATUS),
            render: (v) => <EnumTag map={VEHICLE_STATUS} value={v} />,
        },
        canEdit && {
            title: 'Thao tác',
            key: 'actions',
            width: 120,
            render: (_, v) => (
                <Space size="small">
                    <Button type="text" icon={<EditOutlined />} title="Sửa" onClick={() => setModal({ open: true, vehicle: v })} />
                    {v.status === 'ACTIVE' && (
                        <Popconfirm
                            title={`Ngừng gửi xe ${v.licensePlate}?`}
                            description="Xe không còn được tính vào phí gửi xe của các đợt sinh nợ sau."
                            onConfirm={() => runAction(() => deactivateVehicle(v.id), `Đã ngừng gửi xe ${v.licensePlate}`)}
                            okText="Ngừng gửi"
                            okButtonProps={{ danger: true }}
                            cancelText="Huỷ"
                        >
                            <Button type="text" danger icon={<StopOutlined />} title="Ngừng gửi" />
                        </Popconfirm>
                    )}
                    {v.status === 'INACTIVE' && (
                        <Popconfirm
                            title={`Gửi lại xe ${v.licensePlate}?`}
                            onConfirm={() =>
                                runAction(
                                    () => updateVehicle(v.id, toUpdateRequest(v, { status: 'ACTIVE' })),
                                    `Đã gửi lại xe ${v.licensePlate}`
                                )
                            }
                            okText="Gửi lại"
                            cancelText="Huỷ"
                        >
                            <Button type="text" icon={<UndoOutlined />} title="Gửi lại" />
                        </Popconfirm>
                    )}
                </Space>
            ),
        },
    ].filter(Boolean);

    return (
        <>
            <PageHeader
                title="Quản lý gửi xe"
                extra={
                    canEdit && (
                        <Button type="primary" icon={<PlusOutlined />} onClick={() => setModal({ open: true, vehicle: null })}>
                            Đăng ký xe
                        </Button>
                    )
                }
            />

            <Row gutter={16} style={{ marginBottom: 16 }}>
                <Col xs={24} sm={8}>
                    <Card size="small">
                        <Statistic title="Xe đang gửi (theo bộ lọc)" value={stats.active} />
                    </Card>
                </Col>
                <Col xs={24} sm={8}>
                    <Card size="small">
                        <Statistic title="Xe máy" value={stats.motorbikes} />
                    </Card>
                </Col>
                <Col xs={24} sm={8}>
                    <Card size="small">
                        <Statistic title="Ô tô" value={stats.cars} />
                    </Card>
                </Col>
            </Row>

            <Card>
                <Space wrap style={{ marginBottom: 16 }}>
                    <Input
                        placeholder="Tìm biển số, chủ xe, căn..."
                        prefix={<SearchOutlined />}
                        allowClear
                        value={search}
                        onChange={(e) => setSearch(e.target.value)}
                        style={{ width: 240 }}
                    />
                    <ApartmentSelect
                        apartments={apartments}
                        allowClear
                        placeholder="Căn hộ"
                        value={filters.apartmentId}
                        onChange={setFilter('apartmentId')}
                        style={{ width: 220 }}
                    />
                    <Select
                        placeholder="Loại xe"
                        allowClear
                        value={filters.vehicleType}
                        onChange={setFilter('vehicleType')}
                        options={toOptions(VEHICLE_TYPE)}
                        style={{ width: 130 }}
                    />
                    <Select
                        placeholder="Trạng thái"
                        allowClear
                        value={filters.status}
                        onChange={setFilter('status')}
                        options={toOptions(VEHICLE_STATUS)}
                        style={{ width: 140 }}
                    />
                    <Button icon={<ReloadOutlined />} onClick={load} />
                </Space>

                <Table
                    rowKey="id"
                    loading={loading}
                    dataSource={filtered}
                    columns={columns}
                    pagination={{ pageSize: 10, showTotal: (total) => `${total} xe`, hideOnSinglePage: true }}
                    scroll={{ x: 900 }}
                />
            </Card>

            <VehicleFormModal
                open={modal.open}
                vehicle={modal.vehicle}
                apartments={apartments}
                defaultApartmentId={filters.apartmentId}
                onCancel={closeModal}
                onSubmit={handleSubmit}
            />
        </>
    );
}
