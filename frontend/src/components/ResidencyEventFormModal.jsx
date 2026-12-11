import { DatePicker, Form, Input, Radio } from 'antd';
import { DATE_FORMAT, notBefore, toDateString } from '../utils/date';
import { RESIDENCY_CHANGE_TYPE } from '../utils/enums';
import { omitBlank } from '../utils/form';
import FormModal from './FormModal';

// Backend (ResidencyEventService) chỉ nhận 2 loại: bắt đầu tạm vắng và quay về
const CHANGE_TYPE_OPTIONS = ['TAM_VANG', 'QUAY_VE'].map((value) => ({ value, label: RESIDENCY_CHANGE_TYPE[value].label }));

/** Ô ngày đổi nhãn theo loại: tạm vắng thì nhập ngày đi + ngày dự kiến về, quay về thì nhập ngày về thực tế. */
function DateFields() {
    const isAbsence = Form.useWatch('changeType') !== 'QUAY_VE';
    return (
        <>
            <Form.Item
                name="startDate"
                label={isAbsence ? 'Ngày đi' : 'Ngày về thực tế'}
                rules={[{ required: true, message: 'Vui lòng chọn ngày' }]}
            >
                <DatePicker format={DATE_FORMAT} style={{ width: '100%' }} />
            </Form.Item>
            {isAbsence && (
                <Form.Item
                    name="expectedReturnDate"
                    label="Ngày dự kiến về"
                    dependencies={['startDate']}
                    rules={[notBefore('startDate', 'Ngày dự kiến về không được trước ngày đi')]}
                >
                    <DatePicker format={DATE_FORMAT} style={{ width: '100%' }} />
                </Form.Item>
            )}
        </>
    );
}

/**
 * Popup khai báo tạm vắng / quay về cho một nhân khẩu: POST /residents/{id}/residency-events,
 * theo ResidencyEventRequest của backend (nhánh feat/be1-residency-flow).
 * - Tạm vắng (TAM_VANG): ngày đi, ngày dự kiến về (không bắt buộc), lý do.
 * - Quay về (QUAY_VE): ngày về thực tế, lý do. Chỉ ghi được khi nhân khẩu đang có đợt tạm vắng chưa đóng.
 * Backend không cho sửa / xoá khai báo đã ghi, nên popup này chỉ dùng để thêm mới.
 *
 * Props:
 * - resident: nhân khẩu được khai báo (bắt buộc). Trang cha gọi API với resident.id.
 * - defaultChangeType: loại chọn sẵn, VD 'QUAY_VE' khi bấm nút "Ghi nhận quay về" (mặc định 'TAM_VANG').
 */
export default function ResidencyEventFormModal({ open, resident, defaultChangeType = 'TAM_VANG', onCancel, onSubmit }) {
    const toRequest = (values) =>
        omitBlank({
            ...values,
            startDate: toDateString(values.startDate),
            expectedReturnDate: toDateString(values.expectedReturnDate),
        });

    return (
        <FormModal
            open={open}
            record={null}
            title={`Khai báo tạm vắng / quay về: ${resident?.fullName ?? ''}`}
            okText="Ghi nhận"
            initialValues={{ changeType: defaultChangeType }}
            toRequest={toRequest}
            onCancel={onCancel}
            onSubmit={onSubmit}
        >
            <Form.Item name="changeType" label="Loại khai báo" rules={[{ required: true }]}>
                <Radio.Group options={CHANGE_TYPE_OPTIONS} optionType="button" buttonStyle="solid" />
            </Form.Item>
            <DateFields />
            <Form.Item name="reason" label="Lý do">
                <Input.TextArea rows={3} />
            </Form.Item>
        </FormModal>
    );
}
