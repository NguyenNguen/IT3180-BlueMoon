import { DatePicker, Form, Input, Select } from 'antd';
import { DATE_FORMAT, notBefore, toDateString, toDayjs } from '../utils/date';
import { RESIDENCY_CHANGE_TYPE, toOptions } from '../utils/enums';
import FormModal from './FormModal';

const toFormValues = (log) => ({
    ...log,
    startDate: toDayjs(log.startDate),
    endDate: toDayjs(log.endDate),
});

/**
 * Popup khai báo biến đổi nhân khẩu (tạm trú, tạm vắng, chuyển đến, chuyển đi) cho một nhân khẩu.
 * Ràng buộc theo bảng residency_logs trong schema.sql.
 * - resident: nhân khẩu được khai báo (bắt buộc), lấy resident.id làm residentId.
 * - log: null khi thêm mới, object khi sửa.
 */
export default function ResidencyLogFormModal({ open, resident, log, onCancel, onSubmit }) {
    const toRequest = (values) => ({
        ...values,
        residentId: resident?.id,
        startDate: toDateString(values.startDate),
        endDate: toDateString(values.endDate),
    });

    return (
        <FormModal
            open={open}
            record={log}
            title={`${log ? 'Sửa khai báo' : 'Khai báo biến đổi'}: ${resident?.fullName ?? ''}`}
            initialValues={{ changeType: 'TAM_VANG' }}
            toFormValues={toFormValues}
            toRequest={toRequest}
            onCancel={onCancel}
            onSubmit={onSubmit}
        >
            <Form.Item name="changeType" label="Loại biến đổi" rules={[{ required: true }]}>
                <Select options={toOptions(RESIDENCY_CHANGE_TYPE)} />
            </Form.Item>
            <Form.Item name="startDate" label="Từ ngày" rules={[{ required: true, message: 'Vui lòng chọn ngày bắt đầu' }]}>
                <DatePicker format={DATE_FORMAT} style={{ width: '100%' }} />
            </Form.Item>
            <Form.Item
                name="endDate"
                label="Đến ngày"
                dependencies={['startDate']}
                rules={[notBefore('startDate', 'Ngày kết thúc phải sau ngày bắt đầu')]}
            >
                <DatePicker format={DATE_FORMAT} style={{ width: '100%' }} />
            </Form.Item>
            <Form.Item name="reason" label="Lý do">
                <Input.TextArea rows={3} />
            </Form.Item>
        </FormModal>
    );
}
