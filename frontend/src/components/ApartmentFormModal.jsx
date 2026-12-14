import { Col, Form, Input, InputNumber, Row, Select } from 'antd';
import { APARTMENT_STATUS, APARTMENT_TYPE, toOptions } from '../utils/enums';
import { omitBlank } from '../utils/form';
import FormModal from './FormModal';

const OWNER_FIELDS = ['ownerName', 'ownerPhone'];

/**
 * Popup thêm / sửa căn hộ, theo ApartmentCreateRequest / ApartmentUpdateRequest của backend.
 * - apartment: null khi thêm mới, object (ApartmentResponse) khi sửa.
 * - onSubmit(values): gọi createApartment / updateApartment, trả về Promise (xem FormModal).
 * Khi sửa (PATCH), ô chủ căn / SĐT để trống được gửi "" để backend xoá thông tin cũ.
 */
export default function ApartmentFormModal({ open, apartment, onCancel, onSubmit }) {
    const toRequest = (values) => {
        const request = omitBlank(values);
        if (apartment) OWNER_FIELDS.forEach((field) => (request[field] = request[field] ?? ''));
        return request;
    };

    return (
        <FormModal
            open={open}
            record={apartment}
            title={apartment ? `Sửa căn hộ ${apartment.apartmentCode}` : 'Thêm căn hộ'}
            initialValues={{ apartmentType: 'RESIDENTIAL', status: 'OCCUPIED' }}
            toRequest={toRequest}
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
            <Row gutter={12}>
                <Col span={12}>
                    <Form.Item name="floor" label="Tầng" rules={[{ required: true, message: 'Vui lòng nhập tầng' }]}>
                        <InputNumber min={1} max={30} precision={0} style={{ width: '100%' }} />
                    </Form.Item>
                </Col>
                <Col span={12}>
                    <Form.Item
                        name="areaM2"
                        label="Diện tích (m²)"
                        rules={[{ required: true, message: 'Vui lòng nhập diện tích' }]}
                    >
                        <InputNumber min={0.01} max={999999.99} precision={2} style={{ width: '100%' }} />
                    </Form.Item>
                </Col>
            </Row>
            <Row gutter={12}>
                <Col span={12}>
                    <Form.Item name="apartmentType" label="Loại căn">
                        <Select options={toOptions(APARTMENT_TYPE)} />
                    </Form.Item>
                </Col>
                <Col span={12}>
                    <Form.Item
                        name="status"
                        label="Trạng thái"
                        extra="Chỉ căn Đang ở được sinh công nợ."
                    >
                        <Select options={toOptions(APARTMENT_STATUS)} />
                    </Form.Item>
                </Col>
            </Row>
            <Row gutter={12}>
                <Col span={12}>
                    <Form.Item name="ownerName" label="Chủ căn" rules={[{ max: 100, message: 'Tối đa 100 ký tự' }]}>
                        <Input placeholder="Họ tên chủ căn" />
                    </Form.Item>
                </Col>
                <Col span={12}>
                    <Form.Item
                        name="ownerPhone"
                        label="SĐT chủ căn"
                        rules={[{ pattern: /^0\d{9,10}$/, message: 'Số điện thoại không hợp lệ' }]}
                    >
                        <Input placeholder="VD: 0901234567" />
                    </Form.Item>
                </Col>
            </Row>
        </FormModal>
    );
}
