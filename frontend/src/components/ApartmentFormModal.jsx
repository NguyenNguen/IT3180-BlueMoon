import { Form, Input, InputNumber, Select } from 'antd';
import { APARTMENT_STATUS, APARTMENT_TYPE, toOptions } from '../utils/enums';
import FormModal from './FormModal';

/**
 * Popup thêm / sửa căn hộ. Ràng buộc lấy theo bảng apartments trong schema.sql.
 * - apartment: null khi thêm mới, object khi sửa.
 * - onSubmit(values): gọi createApartment / updateApartment, trả về Promise (xem FormModal).
 */
export default function ApartmentFormModal({ open, apartment, onCancel, onSubmit }) {
    return (
        <FormModal
            open={open}
            record={apartment}
            title={apartment ? `Sửa căn hộ ${apartment.apartmentCode}` : 'Thêm căn hộ'}
            initialValues={{ apartmentType: 'RESIDENTIAL', status: 'OCCUPIED' }}
            onCancel={onCancel}
            onSubmit={onSubmit}
        >
            <Form.Item
                name="apartmentCode"
                label="Mã căn hộ"
                normalize={(value) => value?.toUpperCase()}
                rules={[
                    { required: true, whitespace: true, message: 'Vui lòng nhập mã căn hộ' },
                    { max: 20, message: 'Tối đa 20 ký tự' },
                ]}
            >
                <Input placeholder="VD: P1001, K01, PH3001" />
            </Form.Item>
            <Form.Item name="floor" label="Tầng" rules={[{ required: true, message: 'Vui lòng nhập tầng' }]}>
                <InputNumber min={1} precision={0} style={{ width: '100%' }} />
            </Form.Item>
            <Form.Item name="areaM2" label="Diện tích (m²)" rules={[{ required: true, message: 'Vui lòng nhập diện tích' }]}>
                <InputNumber min={0.01} max={999999.99} precision={2} style={{ width: '100%' }} />
            </Form.Item>
            <Form.Item name="apartmentType" label="Loại căn hộ" rules={[{ required: true }]}>
                <Select options={toOptions(APARTMENT_TYPE)} />
            </Form.Item>
            <Form.Item name="status" label="Trạng thái" rules={[{ required: true }]}>
                <Select options={toOptions(APARTMENT_STATUS)} />
            </Form.Item>
            <Form.Item name="ownerName" label="Tên chủ hộ" rules={[{ max: 100, message: 'Tối đa 100 ký tự' }]}>
                <Input />
            </Form.Item>
            <Form.Item
                name="ownerPhone"
                label="SĐT chủ hộ"
                rules={[{ pattern: /^0\d{9,10}$/, message: 'Số điện thoại không hợp lệ' }]}
            >
                <Input />
            </Form.Item>
        </FormModal>
    );
}
