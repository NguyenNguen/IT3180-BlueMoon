import { Form, Input, InputNumber } from 'antd';
import { omitBlank } from '../utils/form';
import FormModal from './FormModal';

/**
 * Popup thêm / sửa căn hộ, theo ApartmentCreateRequest / ApartmentUpdateRequest của backend
 * (nhánh feat/be1-residency-flow): chỉ gồm mã căn hộ, tầng (1-30) và diện tích.
 * - apartment: null khi thêm mới, object (ApartmentResponse) khi sửa.
 * - onSubmit(values): gọi createApartment / updateApartment, trả về Promise (xem FormModal).
 */
export default function ApartmentFormModal({ open, apartment, onCancel, onSubmit }) {
    return (
        <FormModal
            open={open}
            record={apartment}
            title={apartment ? `Sửa căn hộ ${apartment.apartmentCode}` : 'Thêm căn hộ'}
            toRequest={omitBlank}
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
                <InputNumber min={1} max={30} precision={0} style={{ width: '100%' }} />
            </Form.Item>
            <Form.Item name="areaM2" label="Diện tích (m²)" rules={[{ required: true, message: 'Vui lòng nhập diện tích' }]}>
                <InputNumber min={0.01} max={999999.99} precision={2} style={{ width: '100%' }} />
            </Form.Item>
        </FormModal>
    );
}
