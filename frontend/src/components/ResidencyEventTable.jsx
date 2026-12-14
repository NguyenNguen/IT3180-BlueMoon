import { App, Table, Tag, Typography } from 'antd';
import { useEffect, useState } from 'react';
import { getErrorMessage } from '../api/axiosClient';
import { RESIDENCY_CHANGE_TYPE } from '../utils/enums';
import { formatDate, formatDateTime } from '../utils/format';
import EnumTag from './EnumTag';

const PAGE_SIZE = 10;

/**
 * Bảng lịch sử biến động cư trú, tải theo trang từ API (mới nhất trước).
 * - fetchPage({ page, size }): getResidentEvents(id, ...) hoặc getApartmentEvents(id, ...).
 * - reloadKey: đổi giá trị để tải lại (VD sau khi ghi biến động mới).
 * - apartmentCodes: Map id căn -> mã căn, để hiện mã thay cho ID.
 * - residentNames: Map id cư dân -> họ tên (lịch sử theo căn), bỏ trống thì ẩn cột cư dân.
 * - onResidentClick(residentId): bấm vào cư dân để mở hồ sơ, kể cả người đã chuyển đi khỏi căn.
 * - brief: bản rút gọn cho ACCOUNTANT (backend không trả lý do / thời điểm ghi) nên ẩn hai cột đó.
 */
export default function ResidencyEventTable({
    fetchPage,
    reloadKey,
    apartmentCodes = new Map(),
    residentNames,
    onResidentClick,
    brief = false,
}) {
    const { message } = App.useApp();
    const [data, setData] = useState({ items: [], totalElements: 0 });
    const [page, setPage] = useState(0);
    const [loading, setLoading] = useState(false);

    useEffect(() => {
        let cancelled = false;
        setLoading(true);
        fetchPage({ page, size: PAGE_SIZE })
            .then((result) => !cancelled && setData(result))
            .catch((error) => message.error(getErrorMessage(error, 'Không tải được lịch sử biến động')))
            .finally(() => !cancelled && setLoading(false));
        return () => {
            cancelled = true;
        };
    }, [fetchPage, page, reloadKey, message]);

    const codeOf = (id) => (id ? apartmentCodes.get(id) ?? `#${id}` : null);

    const columns = [
        ...(residentNames
            ? [
                  {
                      title: 'Cư dân',
                      dataIndex: 'residentId',
                      render: (id) => {
                          const name = residentNames.get(id) ?? `Cư dân #${id}`;
                          return onResidentClick ? (
                              <Typography.Link onClick={() => onResidentClick(id)}>{name}</Typography.Link>
                          ) : (
                              name
                          );
                      },
                  },
              ]
            : []),
        {
            title: 'Biến động',
            dataIndex: 'changeType',
            width: 120,
            render: (value) => <EnumTag map={RESIDENCY_CHANGE_TYPE} value={value} />,
        },
        {
            title: 'Ngày hiệu lực',
            key: 'dates',
            width: 190,
            render: (_, e) => (
                <div>
                    {formatDate(e.startDate)}
                    {e.endDate && ` → ${formatDate(e.endDate)}`}
                    {e.changeType === 'TAM_VANG' && !e.endDate && e.expectedReturnDate && (
                        <div>
                            <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                                Dự kiến về {formatDate(e.expectedReturnDate)}
                            </Typography.Text>
                        </div>
                    )}
                    {e.absenceEndType && (
                        <div>
                            <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                                Kết thúc bởi: {RESIDENCY_CHANGE_TYPE[e.absenceEndType]?.label ?? e.absenceEndType}
                            </Typography.Text>
                        </div>
                    )}
                </div>
            ),
        },
        {
            title: 'Căn hộ',
            key: 'apartment',
            width: 130,
            render: (_, e) =>
                e.destinationApartmentId ? (
                    `${codeOf(e.apartmentId) ?? '?'} → ${codeOf(e.destinationApartmentId)}`
                ) : (
                    codeOf(e.apartmentId) ?? <Typography.Text type="secondary">Chưa xác minh</Typography.Text>
                ),
        },
        !brief && {
            title: 'Lý do',
            dataIndex: 'reason',
            render: (reason, e) => (
                <>
                    {reason}
                    {e.legacyAbsence && <Tag color="warning">Dữ liệu cũ cần đối soát</Tag>}
                </>
            ),
        },
        !brief && { title: 'Ghi lúc', dataIndex: 'createdAt', width: 140, render: formatDateTime },
    ].filter(Boolean);

    return (
        <Table
            rowKey="id"
            size="small"
            loading={loading}
            dataSource={data.items}
            columns={columns}
            locale={{ emptyText: 'Chưa có biến động nào' }}
            pagination={{
                current: page + 1,
                pageSize: PAGE_SIZE,
                total: data.totalElements,
                onChange: (p) => setPage(p - 1),
                hideOnSinglePage: true,
            }}
            scroll={{ x: 700 }}
        />
    );
}
