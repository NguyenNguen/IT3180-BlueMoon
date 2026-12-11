import { BellOutlined } from '@ant-design/icons';
import { Badge, Button, Empty, Popover, Spin, Tag, Typography } from 'antd';
import dayjs from 'dayjs';
import { useCallback, useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { getFeeCampaigns } from '../api/feeApi';
import { getPayments } from '../api/paymentApi';
import { FEE_CATEGORY } from '../utils/enums';
import { formatDate } from '../utils/format';

/** Số ngày tính là "sắp hết hạn", kể cả hôm nay. */
const DUE_SOON_DAYS = 7;

/**
 * Đợt thu (trừ tự nguyện) có hạn nộp trong DUE_SOON_DAYS ngày tới mà còn căn chưa nộp đủ
 * hoặc chưa sinh công nợ. Trả [{ ...campaign, daysLeft, unpaid, total }], hạn gần nhất trước.
 */
async function loadDueCampaigns() {
    const today = dayjs().startOf('day');
    const campaigns = (await getFeeCampaigns())
        .filter((c) => c.feeCategory !== 'TU_NGUYEN' && c.dueDate)
        .map((c) => ({ ...c, daysLeft: dayjs(c.dueDate).diff(today, 'day') }))
        .filter((c) => c.daysLeft >= 0 && c.daysLeft < DUE_SOON_DAYS)
        .sort((a, b) => a.daysLeft - b.daysLeft);

    const withCounts = await Promise.all(
        campaigns.map((c) =>
            getPayments({ campaignId: c.id }).then((rows) => ({
                ...c,
                total: rows.length,
                unpaid: rows.filter((p) => p.status !== 'DA_NOP').length,
            }))
        )
    );
    return withCounts.filter((c) => c.total === 0 || c.unpaid > 0);
}

const daysLeftTag = (days) =>
    days === 0 ? <Tag color="red">Hết hạn hôm nay</Tag> : <Tag color={days <= 2 ? 'orange' : 'blue'}>Còn {days} ngày</Tag>;

/** Chuông thông báo trên header: các đợt thu sắp hết hạn còn căn chưa nộp đủ. Bấm một đợt để mở ở trang Thu phí. */
export default function DueCampaignsBell() {
    const navigate = useNavigate();
    const [items, setItems] = useState([]);
    const [loading, setLoading] = useState(false);
    const [open, setOpen] = useState(false);

    const refresh = useCallback(() => {
        setLoading(true);
        loadDueCampaigns()
            .then(setItems)
            .catch(() => {}) // chuông là phụ, lỗi (VD 403) thì giữ danh sách cũ
            .finally(() => setLoading(false));
    }, []);

    useEffect(() => {
        refresh();
    }, [refresh]);

    const handleOpenChange = (next) => {
        setOpen(next);
        if (next) refresh();
    };

    const goTo = (campaign) => {
        setOpen(false);
        navigate(`/payments?campaignId=${campaign.id}`);
    };

    const content = (
        <Spin spinning={loading}>
            <div style={{ width: 340, maxHeight: 360, overflowY: 'auto' }}>
                {items.length === 0 ? (
                    <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={`Không có đợt thu nào hết hạn trong ${DUE_SOON_DAYS} ngày tới`} />
                ) : (
                    items.map((c) => (
                        <div
                            key={c.id}
                            role="button"
                            tabIndex={0}
                            onClick={() => goTo(c)}
                            onKeyDown={(e) => e.key === 'Enter' && goTo(c)}
                            className="due-campaign-item"
                            style={{ padding: '8px 4px', borderBottom: '1px solid var(--bm-border)', cursor: 'pointer' }}
                        >
                            <div style={{ display: 'flex', justifyContent: 'space-between', gap: 8 }}>
                                <Typography.Text strong ellipsis style={{ flex: 1 }}>
                                    {c.title}
                                </Typography.Text>
                                {daysLeftTag(c.daysLeft)}
                            </div>
                            <Typography.Text type="secondary" style={{ fontSize: 12 }}>
                                {FEE_CATEGORY[c.feeCategory]?.label ?? c.feeCategory} · Hạn {formatDate(c.dueDate)} ·{' '}
                                {c.total === 0 ? (
                                    <Typography.Text type="warning" style={{ fontSize: 12 }}>
                                        chưa sinh công nợ
                                    </Typography.Text>
                                ) : (
                                    `${c.unpaid}/${c.total} căn chưa nộp đủ`
                                )}
                            </Typography.Text>
                        </div>
                    ))
                )}
            </div>
        </Spin>
    );

    return (
        <Popover
            title="Đợt thu sắp hết hạn"
            content={content}
            trigger="click"
            placement="bottomRight"
            open={open}
            onOpenChange={handleOpenChange}
        >
            <Badge count={items.length} size="small">
                <Button
                    type="text"
                    shape="circle"
                    title="Đợt thu sắp hết hạn"
                    icon={<BellOutlined style={{ fontSize: 18, color: 'var(--bm-text-secondary)' }} />}
                />
            </Badge>
        </Popover>
    );
}
