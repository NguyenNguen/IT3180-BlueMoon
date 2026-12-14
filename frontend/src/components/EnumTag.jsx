import { Tag } from 'antd';

/**
 * Hiển thị một giá trị ENUM thành Tag có nhãn tiếng Việt.
 * Ví dụ: <EnumTag map={PAYMENT_STATUS} value="DA_NOP" />
 */
export default function EnumTag({ map, value }) {
    if (!value) return null;
    const item = map[value];
    if (!item) return <Tag>{value}</Tag>;
    return <Tag color={item.color}>{item.label}</Tag>;
}
