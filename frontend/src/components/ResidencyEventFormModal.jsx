import { Alert, DatePicker, Form, Input, Select } from 'antd';
import dayjs from 'dayjs';
import { DATE_FORMAT, notBefore, toDateString } from '../utils/date';
import { RESIDENCY_CHANGE_TYPE } from '../utils/enums';
import { omitBlank } from '../utils/form';
import ApartmentSelect from './ApartmentSelect';
import FormModal from './FormModal';

/** Các loại biến động theo trạng thái hồ sơ (ResidencyEventService). */
const ACTIVE_TYPES = ['TAM_VANG', 'QUAY_VE', 'CHUYEN_CAN', 'CHUYEN_DI', 'KHAI_TU'];
const READMIT_TYPES = ['CHUYEN_DEN', 'TAM_TRU']; // tiếp nhận lại người đã chuyển đi

/** Loại cần chọn căn đích; các loại còn lại dùng căn hiện tại (backend trả 400 nếu gửi apartmentId). */
const NEEDS_APARTMENT = ['CHUYEN_CAN', 'CHUYEN_DEN', 'TAM_TRU'];

const DATE_LABEL = {
    TAM_VANG: 'Ngày đi',
    QUAY_VE: 'Ngày về thực tế',
    CHUYEN_CAN: 'Ngày chuyển căn',
    CHUYEN_DI: 'Ngày chuyển đi',
    KHAI_TU: 'Ngày mất',
    CHUYEN_DEN: 'Ngày tiếp nhận',
    TAM_TRU: 'Ngày tiếp nhận',
};

const HINT = {
    TAM_VANG: 'Giữ nguyên căn và loại cư trú. Ghi "Quay về" khi cư dân trở lại.',
    QUAY_VE: 'Chỉ ghi được khi cư dân đang có đợt tạm vắng chưa kết thúc.',
    CHUYEN_CAN: 'Nếu cư dân đang tạm vắng, cần ghi "Quay về" trước khi chuyển căn.',
    CHUYEN_DI: 'Kết thúc cư trú tại căn. Có thể tiếp nhận lại sau bằng "Chuyển đến" hoặc "Tạm trú".',
    KHAI_TU: 'Kết thúc cư trú và khoá mọi biến động sau này của hồ sơ.',
    CHUYEN_DEN: 'Tiếp nhận lại cư dân đã chuyển đi, ngày tiếp nhận phải sau ngày chuyển đi.',
    TAM_TRU: 'Tiếp nhận lại cư dân đã chuyển đi theo diện tạm trú.',
};

function TypeDependentFields({ resident, apartments }) {
    const changeType = Form.useWatch('changeType');
    const destinations = apartments.filter((a) => changeType !== 'CHUYEN_CAN' || a.id !== resident?.apartmentId);

    return (
        <>
            {changeType && <Alert type="info" showIcon message={HINT[changeType]} style={{ marginBottom: 16 }} />}
            {NEEDS_APARTMENT.includes(changeType) && (
                <Form.Item
                    name="apartmentId"
                    label={changeType === 'CHUYEN_CAN' ? 'Căn chuyển đến' : 'Căn tiếp nhận'}
                    rules={[{ required: true, message: 'Vui lòng chọn căn hộ' }]}
                >
                    <ApartmentSelect apartments={destinations} />
                </Form.Item>
            )}
            <Form.Item
                name="startDate"
                label={DATE_LABEL[changeType] ?? 'Ngày hiệu lực'}
                rules={[{ required: true, message: 'Vui lòng chọn ngày' }]}
            >
                <DatePicker format={DATE_FORMAT} style={{ width: '100%' }} />
            </Form.Item>
            {changeType === 'TAM_VANG' && (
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
 * Popup ghi biến động cư trú: POST /residents/{id}/residency-events (ResidencyEventRequest).
 * Backend không cho sửa / xoá biến động đã ghi, nên popup chỉ dùng để thêm mới.
 *
 * Props:
 * - resident: ResidentDetailsResponse của cư dân (cần residencyStatus và apartmentId).
 * - apartments: danh sách căn hộ để chọn căn đích.
 */
export default function ResidencyEventFormModal({ open, resident, apartments = [], onCancel, onSubmit }) {
    const isMovedOut = resident?.residencyStatus === 'DA_CHUYEN_DI';
    const types = isMovedOut ? READMIT_TYPES : ACTIVE_TYPES;

    const toRequest = ({ changeType, apartmentId, startDate, expectedReturnDate, reason }) =>
        omitBlank({
            changeType,
            startDate: toDateString(startDate),
            reason,
            apartmentId: NEEDS_APARTMENT.includes(changeType) ? apartmentId : null,
            expectedReturnDate: changeType === 'TAM_VANG' ? toDateString(expectedReturnDate) : null,
        });

    return (
        <FormModal
            open={open}
            record={null}
            title={`Ghi biến động cư trú: ${resident?.fullName ?? ''}`}
            okText="Ghi nhận"
            initialValues={{ changeType: types[0], startDate: dayjs() }}
            toRequest={toRequest}
            onCancel={onCancel}
            onSubmit={onSubmit}
        >
            <Form.Item name="changeType" label="Loại biến động" rules={[{ required: true }]}>
                <Select options={types.map((value) => ({ value, label: RESIDENCY_CHANGE_TYPE[value].label }))} />
            </Form.Item>
            <TypeDependentFields resident={resident} apartments={apartments} />
            <Form.Item name="reason" label="Lý do" rules={[{ max: 2000, message: 'Tối đa 2000 ký tự' }]}>
                <Input.TextArea rows={2} placeholder="Không ghi số CCCD vào lý do" />
            </Form.Item>
        </FormModal>
    );
}
