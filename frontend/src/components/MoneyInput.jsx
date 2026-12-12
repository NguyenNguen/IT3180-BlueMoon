import { InputNumber } from 'antd';

/** 1500000 -> "1.500.000" khi đang nhập */
const formatter = (value) => (value === undefined || value === null || value === '' ? '' : `${value}`.replace(/\B(?=(\d{3})+(?!\d))/g, '.'));
const parser = (value) => value?.replace(/\./g, '') ?? '';

/**
 * Ô nhập số tiền VNĐ, có dấu chấm ngăn cách hàng nghìn.
 * Giới hạn theo cột DECIMAL(12, 2) trong bluemoon_schema.sql. Dùng được trong <Form.Item>.
 */
export default function MoneyInput(props) {
    return (
        <InputNumber
            min={0}
            max={9999999999}
            step={1000}
            precision={0}
            formatter={formatter}
            parser={parser}
            suffix="₫"
            style={{ width: '100%' }}
            {...props}
        />
    );
}
