import { AutoComplete, DatePicker, Form, Input, Select } from 'antd';
import { DATE_FORMAT, isFutureDate, notBefore, toDateString, toDayjs } from '../utils/date';
import { GENDER, RESIDENCY_STATUS, toOptions } from '../utils/enums';
import ApartmentSelect from './ApartmentSelect';
import FormModal from './FormModal';

const RELATIONSHIP_OPTIONS = ['Chủ hộ', 'Vợ', 'Chồng', 'Con', 'Bố', 'Mẹ', 'Anh', 'Chị', 'Em', 'Cháu', 'Người thuê'].map(
    (value) => ({ value })
);

const toFormValues = (resident) => ({
    ...resident,
    dateOfBirth: toDayjs(resident.dateOfBirth),
    moveInDate: toDayjs(resident.moveInDate),
    moveOutDate: toDayjs(resident.moveOutDate),
});

const toRequest = (values) => ({
    ...values,
    dateOfBirth: toDateString(values.dateOfBirth),
    moveInDate: toDateString(values.moveInDate),
    moveOutDate: toDateString(values.moveOutDate),
});

/**
 * Popup thêm / sửa nhân khẩu. Ràng buộc theo bảng residents trong schema.sql.
 * - resident: null khi thêm mới, object khi sửa.
 * - apartments: danh sách căn hộ cho ô chọn căn hộ.
 * - defaultApartmentId: chọn sẵn căn hộ khi thêm từ trang chi tiết căn hộ (không bắt buộc).
 */
export default function ResidentFormModal({ open, resident, apartments, defaultApartmentId, onCancel, onSubmit }) {
    return (
        <FormModal
            open={open}
            record={resident}
            title={resident ? `Sửa nhân khẩu ${resident.fullName}` : 'Thêm nhân khẩu'}
            initialValues={{ apartmentId: defaultApartmentId, residencyStatus: 'THUONG_TRU' }}
            toFormValues={toFormValues}
            toRequest={toRequest}
            onCancel={onCancel}
            onSubmit={onSubmit}
        >
            <Form.Item name="apartmentId" label="Căn hộ" rules={[{ required: true, message: 'Vui lòng chọn căn hộ' }]}>
                <ApartmentSelect apartments={apartments} />
            </Form.Item>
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
            <Form.Item name="gender" label="Giới tính">
                <Select options={toOptions(GENDER)} allowClear />
            </Form.Item>
            <Form.Item
                name="cccd"
                label="Số CCCD / CMND"
                rules={[{ pattern: /^(\d{9}|\d{12})$/, message: 'CCCD gồm 12 số hoặc CMND gồm 9 số' }]}
            >
                <Input />
            </Form.Item>
            <Form.Item
                name="phone"
                label="Số điện thoại"
                rules={[{ pattern: /^0\d{9,10}$/, message: 'Số điện thoại không hợp lệ' }]}
            >
                <Input />
            </Form.Item>
            <Form.Item name="relationshipToOwner" label="Quan hệ với chủ hộ" rules={[{ max: 50, message: 'Tối đa 50 ký tự' }]}>
                <AutoComplete options={RELATIONSHIP_OPTIONS} placeholder="VD: Chủ hộ, Vợ, Con..." />
            </Form.Item>
            <Form.Item name="residencyStatus" label="Tình trạng cư trú" rules={[{ required: true }]}>
                <Select options={toOptions(RESIDENCY_STATUS)} />
            </Form.Item>
            <Form.Item name="moveInDate" label="Ngày chuyển đến">
                <DatePicker format={DATE_FORMAT} style={{ width: '100%' }} />
            </Form.Item>
            <Form.Item
                name="moveOutDate"
                label="Ngày chuyển đi"
                dependencies={['moveInDate']}
                rules={[notBefore('moveInDate', 'Ngày chuyển đi phải sau ngày chuyển đến')]}
            >
                <DatePicker format={DATE_FORMAT} style={{ width: '100%' }} />
            </Form.Item>
        </FormModal>
    );
}
