import { EditOutlined, EyeInvisibleOutlined, EyeOutlined, PlusOutlined, SearchOutlined } from '@ant-design/icons';
import { App, Button, Card, Flex, Input, Popconfirm, Select, Space, Switch, Table, Tag, Tooltip, Typography } from 'antd';
import { useCallback, useEffect, useMemo, useState } from 'react';
import { getErrorMessage } from '../api/axiosClient';
import { createFeeType, deactivateFeeType, getFeeTypes, updateFeeType } from '../api/feeApi';
import EnumTag from '../components/EnumTag';
import FeeTypeFormModal from '../components/FeeTypeFormModal';
import PageHeader from '../components/PageHeader';
import { hasRole } from '../utils/auth';
import { FEE_CATEGORY, VEHICLE_TYPE, toOptions } from '../utils/enums';
import { formatCurrency } from '../utils/format';
import { byBoolean, byEnumLabel, byNumber, byText, matchesSearch } from '../utils/table';

/** Gửi lại toàn bộ thông tin loại phí khi chỉ đổi trạng thái (PUT cần đủ trường bắt buộc). */
const toUpdateRequest = (feeType, changes) => ({
    name: feeType.name,
    category: feeType.category,
    unitPrice: feeType.unitPrice,
    unit: feeType.unit,
    description: feeType.description,
    isActive: feeType.isActive,
    ...changes,
});

/**
 * Danh mục khoản thu (Luồng 3A). Xem: ADMIN, ACCOUNTANT (để chọn khi tạo đợt thu). Thêm / sửa / ngừng áp dụng: chỉ ADMIN.
 */
export default function FeeTypesPage() {
    const { message } = App.useApp();
    const canEdit = hasRole(['ADMIN']);

    const [feeTypes, setFeeTypes] = useState([]);
    const [loading, setLoading] = useState(false);
    const [category, setCategory] = useState();
    const [showInactive, setShowInactive] = useState(false);
    const [search, setSearch] = useState('');
    const [modal, setModal] = useState({ open: false, feeType: null });

    const loadFeeTypes = useCallback(async () => {
        setLoading(true);
        try {
            setFeeTypes(await getFeeTypes({ category, activeOnly: !showInactive }));
        } catch (error) {
            message.error(getErrorMessage(error, 'Không tải được danh mục khoản thu'));
        } finally {
            setLoading(false);
        }
    }, [category, showInactive, message]);

    useEffect(() => {
        loadFeeTypes();
    }, [loadFeeTypes]);

    const filtered = useMemo(
        () => feeTypes.filter((f) => matchesSearch(search, f.name, f.description, FEE_CATEGORY[f.category]?.label)),
        [feeTypes, search]
    );

    const closeModal = () => setModal({ open: false, feeType: null });

    const handleSubmit = async (data) => {
        const editing = modal.feeType;
        const saved = editing ? await updateFeeType(editing.id, data) : await createFeeType(data);
        message.success(editing ? `Đã cập nhật khoản thu "${saved.name}"` : `Đã thêm khoản thu "${saved.name}"`);
        closeModal();
        loadFeeTypes();
    };

    const handleToggleActive = async (feeType) => {
        try {
            if (feeType.isActive) {
                await deactivateFeeType(feeType.id);
                message.success(`Đã ngừng áp dụng "${feeType.name}"`);
            } else {
                await updateFeeType(feeType.id, toUpdateRequest(feeType, { isActive: true }));
                message.success(`Đã áp dụng lại "${feeType.name}"`);
            }
            loadFeeTypes();
        } catch (error) {
            message.error(getErrorMessage(error));
        }
    };

    const columns = [
        {
            title: 'Tên khoản thu',
            dataIndex: 'name',
            sorter: byText('name'),
            render: (name, record) => (
                <div>
                    <Typography.Text strong type={record.isActive ? undefined : 'secondary'}>
                        {name}
                    </Typography.Text>
                    {record.description && (
                        <div>
                            <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                                {record.description}
                            </Typography.Text>
                        </div>
                    )}
                </div>
            ),
        },
        {
            title: 'Nhóm phí',
            dataIndex: 'category',
            width: 190,
            sorter: byEnumLabel('category', FEE_CATEGORY),
            render: (value, record) => (
                <Space size={4} wrap>
                    <EnumTag map={FEE_CATEGORY} value={value} />
                    {value === 'GUI_XE' &&
                        (record.parkingVehicleType ? (
                            <Tag>{VEHICLE_TYPE[record.parkingVehicleType]?.label}</Tag>
                        ) : (
                            <Tooltip title="Loại phí cũ chưa phân loại xe, cần sửa để chọn loại xe trước khi tạo đợt thu">
                                <Tag color="warning">Chưa phân loại xe</Tag>
                            </Tooltip>
                        ))}
                </Space>
            ),
        },
        {
            title: 'Đơn giá',
            dataIndex: 'unitPrice',
            width: 200,
            align: 'right',
            // Khoản tự nguyện không có đơn giá: xếp cuối khi tăng dần.
            sorter: byNumber((f) => (f.category === 'TU_NGUYEN' ? null : f.unitPrice)),
            render: (value, record) =>
                record.category === 'TU_NGUYEN' ? (
                    <Typography.Text type="secondary">Tuỳ tâm</Typography.Text>
                ) : (
                    <div>
                        <Typography.Text strong>{formatCurrency(value)}</Typography.Text>
                        {record.unit && (
                            <div>
                                <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                                    {record.unit}
                                </Typography.Text>
                            </div>
                        )}
                    </div>
                ),
        },
        {
            title: 'Trạng thái',
            dataIndex: 'isActive',
            width: 150,
            sorter: byBoolean('isActive'),
            render: (active) => <Tag color={active ? 'green' : 'default'}>{active ? 'Đang áp dụng' : 'Ngừng áp dụng'}</Tag>,
        },
        ...(canEdit
            ? [
                  {
                      title: 'Thao tác',
                      key: 'actions',
                      width: 110,
                      render: (_, record) => (
                          <Space size="small">
                              <Button
                                  type="text"
                                  icon={<EditOutlined />}
                                  title="Sửa"
                                  onClick={() => setModal({ open: true, feeType: record })}
                              />
                              <Popconfirm
                                  title={record.isActive ? `Ngừng áp dụng "${record.name}"?` : `Áp dụng lại "${record.name}"?`}
                                  description={
                                      record.isActive
                                          ? 'Các đợt thu cũ vẫn giữ nguyên, nhưng không tạo được đợt mới từ khoản này.'
                                          : undefined
                                  }
                                  onConfirm={() => handleToggleActive(record)}
                                  okText="Xác nhận"
                                  cancelText="Huỷ"
                              >
                                  <Button
                                      type="text"
                                      icon={record.isActive ? <EyeInvisibleOutlined /> : <EyeOutlined />}
                                      title={record.isActive ? 'Ngừng áp dụng' : 'Áp dụng lại'}
                                  />
                              </Popconfirm>
                          </Space>
                      ),
                  },
              ]
            : []),
    ];

    return (
        <>
            <PageHeader
                title="Danh mục khoản thu"
                extra={
                    canEdit && (
                        <Button type="primary" icon={<PlusOutlined />} onClick={() => setModal({ open: true, feeType: null })}>
                            Thêm khoản thu
                        </Button>
                    )
                }
            />

            <Card>
                <Flex justify="space-between" wrap gap={12} style={{ marginBottom: 16 }}>
                    <Space wrap>
                        <Input
                            placeholder="Tìm theo tên, mô tả, nhóm phí..."
                            prefix={<SearchOutlined />}
                            allowClear
                            value={search}
                            onChange={(e) => setSearch(e.target.value)}
                            style={{ width: 260 }}
                        />
                        <Select
                            placeholder="Nhóm phí"
                            allowClear
                            value={category}
                            onChange={setCategory}
                            options={toOptions(FEE_CATEGORY)}
                            style={{ width: 160 }}
                        />
                    </Space>
                    <Space>
                        <Typography.Text type="secondary">Hiện khoản ngừng áp dụng</Typography.Text>
                        <Switch checked={showInactive} onChange={setShowInactive} />
                    </Space>
                </Flex>

                <Table rowKey="id" loading={loading} dataSource={filtered} columns={columns} pagination={{ pageSize: 10 }} />
            </Card>

            <FeeTypeFormModal open={modal.open} feeType={modal.feeType} onCancel={closeModal} onSubmit={handleSubmit} />
        </>
    );
}
