import { AutoComplete, DatePicker, Form, Input, Select } from 'antd';
import { DATE_FORMAT, isFutureDate, toDateString, toDayjs } from '../utils/date';
import { RESIDENCY_STATUS } from '../utils/enums';
import { omitBlank } from '../utils/form';
import ApartmentSelect from './ApartmentSelect';
import FormModal from './FormModal';

const RELATIONSHIP_OPTIONS = ['Chủ hộ', 'Vợ', 'Chồng', 'Con', 'Bố', 'Mẹ', 'Anh', 'Chị', 'Em', 'Cháu', 'Người thuê'].map(
    (value) => ({ value })
);

// Khi thêm mới backend chỉ nhận Thường trú hoặc Tạm trú (ResidentCreateRequest)
const CREATE_STATUS_OPTIONS = ['THUONG_TRU', 'TAM_TRU'].map((value) => ({ value, label: RESIDENCY_STATUS[value].label }));

// ResidentResponse không trả về CCCD (backend ẩn đi), nên khi sửa ô CCCD luôn để trống
const toFormValues = (resident) => ({
    fullName: resident.fullName,
    dateOfBirth: toDayjs(resident.dateOfBirth),
});

const toRequest = (values) => omitBlank({ ...values, dateOfBirth: toDateString(values.dateOfBirth) });

/**
 * Popup thêm / sửa nhân khẩu, theo ResidentCreateRequest / ResidentUpdateRequest của backend
 * (nhánh feat/be1-residency-flow).
 * - Thêm mới: căn hộ, họ tên, ngày sinh, CCCD, quan hệ với chủ hộ, tình trạng cư trú.
 * - Sửa (PATCH): chỉ đổi được họ tên, ngày sinh, CCCD. Ô CCCD để trống = giữ nguyên số cũ.
 *   Tạm vắng / quay về khai báo bằng ResidencyEventFormModal.
 *
 * Props:
 * - resident: null khi thêm mới, object (ResidentResponse) khi sửa.
 * - apartments: danh sách căn hộ cho ô chọn căn hộ.
 * - defaultApartmentId: chọn sẵn căn hộ khi thêm từ trang chi tiết căn hộ (không bắt buộc).
 */
export default function ResidentFormModal({ open, resident, apartments, defaultApartmentId, onCancel, onSubmit }) {
    const isEdit = Boolean(resident);

    return (
        <FormModal
            open={open}
            record={resident}
            title={isEdit ? `Sửa nhân khẩu ${resident.fullName}` : 'Thêm nhân khẩu'}
            initialValues={{ apartmentId: defaultApartmentId, residencyStatus: 'THUONG_TRU' }}
            toFormValues={toFormValues}
            toRequest={toRequest}
            onCancel={onCancel}
            onSubmit={onSubmit}
        >
            {!isEdit && (
                <Form.Item name="apartmentId" label="Căn hộ" rules={[{ required: true, message: 'Vui lòng chọn căn hộ' }]}>
                    <ApartmentSelect apartments={apartments} />
                </Form.Item>
            )}
            <Form.Item
                name="fullName"
                label="Họ và tên"
                rules={[
                    { required: true, whitespace: true, message: 'Vui lòng nhập họ tên' },
                    { max: 100, message: 'Tối đa 100 ký tự' },
                ]}
            >
                <Input />
            </Form.Item>
            <Form.Item name="dateOfBirth" label="Ngày sinh">
                <DatePicker format={DATE_FORMAT} disabledDate={isFutureDate} style={{ width: '100%' }} />
            </Form.Item>
            <Form.Item
                name="cccd"
                label="Số CCCD / CMND"
                extra={isEdit ? 'Để trống nếu không đổi số CCCD.' : undefined}
                rules={[{ pattern: /^(\d{9}|\d{12})$/, message: 'CCCD gồm 12 số hoặc CMND gồm 9 số' }]}
            >
                <Input autoComplete="off" />
            </Form.Item>
            {!isEdit && (
                <>
                    <Form.Item
                        name="relationshipToOwner"
                        label="Quan hệ với chủ hộ"
                        rules={[{ max: 50, message: 'Tối đa 50 ký tự' }]}
                    >
                        <AutoComplete options={RELATIONSHIP_OPTIONS} placeholder="VD: Chủ hộ, Vợ, Con..." />
                    </Form.Item>
                    <Form.Item name="residencyStatus" label="Tình trạng cư trú" rules={[{ required: true }]}>
                        <Select options={CREATE_STATUS_OPTIONS} />
                    </Form.Item>
                </>
            )}
        </FormModal>
    );
}
