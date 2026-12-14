import { DatePicker, Form, Select } from 'antd';
import dayjs from 'dayjs';
import { DATE_TIME_FORMAT, MONTH_FORMAT, toDateTimeString, toDayjs } from '../utils/date';
import { UTILITY_STATUS, UTILITY_TYPE, toOptions } from '../utils/enums';
import ApartmentSelect from './ApartmentSelect';
import FormModal from './FormModal';
import MoneyInput from './MoneyInput';

// Form dùng 1 ô chọn tháng (period), API dùng 2 trường billingMonth + billingYear
const toFormValues = (bill) => ({
    ...bill,
    period: dayjs(new Date(bill.billingYear, bill.billingMonth - 1, 1)),
    paymentDate: toDayjs(bill.paymentDate),
});

const toRequest = ({ period, ...values }) => ({
    ...values,
    billingMonth: period.month() + 1,
    billingYear: period.year(),
    paymentDate: values.status === 'DA_NOP' ? toDateTimeString(values.paymentDate) : null,
});

/**
 * Ô trạng thái và ngày nộp. Ngày nộp chỉ hiện và bắt buộc khi trạng thái là Đã nộp,
 * chuyển sang Đã nộp thì tự điền thời điểm hiện tại.
 */
function StatusAndPaymentDateFields() {
    const form = Form.useFormInstance();
    const isPaid = Form.useWatch('status', form) === 'DA_NOP';

    const handleStatusChange = (status) => {
        if (status === 'DA_NOP' && !form.getFieldValue('paymentDate')) form.setFieldValue('paymentDate', dayjs());
    };

    return (
        <>
            <Form.Item name="status" label="Trạng thái" rules={[{ required: true }]}>
                <Select options={toOptions(UTILITY_STATUS)} onChange={handleStatusChange} />
            </Form.Item>
            {isPaid && (
                <Form.Item name="paymentDate" label="Ngày nộp" rules={[{ required: true, message: 'Vui lòng chọn ngày nộp' }]}>
                    <DatePicker showTime={{ format: 'HH:mm' }} format={DATE_TIME_FORMAT} style={{ width: '100%' }} />
                </Form.Item>
            )}
        </>
    );
}

/**
 * Popup thêm / sửa hoá đơn điện, nước, internet thu hộ (v2.0). Ràng buộc theo bảng utility_bills.
 * Mỗi căn hộ chỉ có 1 hoá đơn cho mỗi loại trong 1 tháng (unique key), trùng thì backend báo 409.
 * - bill: null khi thêm mới, object khi sửa.
 * - apartments: danh sách căn hộ cho ô chọn căn hộ.
 */
export default function UtilityBillFormModal({ open, bill, apartments, onCancel, onSubmit }) {
    return (
        <FormModal
            open={open}
            record={bill}
            title={bill ? 'Sửa hoá đơn' : 'Thêm hoá đơn điện, nước, internet'}
            initialValues={{ utilityType: 'DIEN', status: 'CHUA_NOP', period: dayjs().startOf('month') }}
            toFormValues={toFormValues}
            toRequest={toRequest}
            onCancel={onCancel}
            onSubmit={onSubmit}
        >
            <Form.Item name="apartmentId" label="Căn hộ" rules={[{ required: true, message: 'Vui lòng chọn căn hộ' }]}>
                <ApartmentSelect apartments={apartments} />
            </Form.Item>
            <Form.Item name="utilityType" label="Loại dịch vụ" rules={[{ required: true }]}>
                <Select options={toOptions(UTILITY_TYPE)} />
            </Form.Item>
            <Form.Item name="period" label="Kỳ thanh toán" rules={[{ required: true, message: 'Vui lòng chọn tháng' }]}>
                <DatePicker picker="month" format={MONTH_FORMAT} style={{ width: '100%' }} />
            </Form.Item>
            <Form.Item
                name="amount"
                label="Số tiền"
                rules={[
                    { required: true, message: 'Vui lòng nhập số tiền' },
                    { type: 'number', min: 1, message: 'Số tiền phải lớn hơn 0' },
                ]}
            >
                <MoneyInput />
            </Form.Item>
            <StatusAndPaymentDateFields />
        </FormModal>
    );
}
