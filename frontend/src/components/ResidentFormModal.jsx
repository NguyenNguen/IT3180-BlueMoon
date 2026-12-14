import { AutoComplete, Col, DatePicker, Form, Input, Row, Select } from 'antd';
import dayjs from 'dayjs';
import { DATE_FORMAT, isFutureDate, toDateString, toDayjs } from '../utils/date';
import { GENDER, RESIDENCY_STATUS, toOptions } from '../utils/enums';
import { omitBlank } from '../utils/form';
import ApartmentSelect from './ApartmentSelect';
import FormModal from './FormModal';

const RELATIONSHIP_OPTIONS = ['Chủ hộ', 'Vợ', 'Chồng', 'Con', 'Bố', 'Mẹ', 'Anh', 'Chị', 'Em', 'Cháu', 'Người thuê'].map(
    (value) => ({ value })
);

// Khi tiếp nhận, backend chỉ nhận Thường trú hoặc Tạm trú (ResidentCreateRequest)
const CREATE_STATUS_OPTIONS = ['THUONG_TRU', 'TAM_TRU'].map((value) => ({ value, label: RESIDENCY_STATUS[value].label }));

// Trường tuỳ chọn của PATCH /residents/{id}/details: gửi "" để xoá giá trị cũ
const CLEARABLE_FIELDS = ['cccd', 'gender', 'phone', 'relationshipToOwner'];

const toFormValues = (resident) => ({
    fullName: resident.fullName,
    dateOfBirth: toDayjs(resident.dateOfBirth),
    gender: resident.gender ?? undefined,
    cccd: resident.cccd,
    phone: resident.phone,
    relationshipToOwner: resident.relationshipToOwner,
});

/** Ngày sinh không được sau ngày bắt đầu cư trú (backend kiểm tra theo mốc cư trú đầu tiên). */
const dobNotAfterStart = ({ getFieldValue }) => ({
    validator(_, value) {
        const start = getFieldValue('startDate');
        if (!value || !start || !value.isAfter(start, 'day')) return Promise.resolve();
        return Promise.reject(new Error('Ngày sinh không được sau ngày bắt đầu cư trú'));
    },
});

/**
 * Popup tiếp nhận / sửa hồ sơ cư dân.
 * - Tiếp nhận (POST /residents, ResidentCreateRequest): căn hộ, ngày bắt đầu cư trú, họ tên và thông tin cá nhân.
 * - Sửa (PATCH /residents/{id}/details): họ tên, ngày sinh, giới tính, CCCD, SĐT, quan hệ với chủ hộ.
 *   Đổi căn, tạm vắng, chuyển đi... khai báo bằng ResidencyEventFormModal.
 *
 * Props:
 * - resident: null khi tiếp nhận, ResidentDetailsResponse (có CCCD) khi sửa.
 * - apartments: danh sách căn hộ cho ô chọn căn.
 * - defaultApartmentId: chọn sẵn căn hộ đang xem.
 */
export default function ResidentFormModal({ open, resident, apartments, defaultApartmentId, onCancel, onSubmit }) {
    const isEdit = Boolean(resident);

    const toRequest = (values) => {
        const request = omitBlank({
            ...values,
            fullName: values.fullName?.trim(),
            dateOfBirth: toDateString(values.dateOfBirth),
            startDate: toDateString(values.startDate),
        });
        if (isEdit) CLEARABLE_FIELDS.forEach((field) => (request[field] = request[field] ?? ''));
        return request;
    };

    return (
        <FormModal
            open={open}
            record={resident}
            title={isEdit ? `Sửa hồ sơ ${resident.fullName}` : 'Tiếp nhận cư dân'}
            okText={isEdit ? 'Lưu' : 'Tiếp nhận'}
            width={640}
            initialValues={{ apartmentId: defaultApartmentId, residencyStatus: 'THUONG_TRU', startDate: dayjs() }}
            toFormValues={toFormValues}
            toRequest={toRequest}
            onCancel={onCancel}
            onSubmit={onSubmit}
        >
            {!isEdit && (
                <Row gutter={12}>
                    <Col span={12}>
                        <Form.Item name="apartmentId" label="Căn hộ" rules={[{ required: true, message: 'Vui lòng chọn căn hộ' }]}>
                            <ApartmentSelect apartments={apartments} />
                        </Form.Item>
                    </Col>
                    <Col span={6}>
                        <Form.Item name="residencyStatus" label="Cư trú">
                            <Select options={CREATE_STATUS_OPTIONS} />
                        </Form.Item>
                    </Col>
                    <Col span={6}>
                        <Form.Item
                            name="startDate"
                            label="Ngày bắt đầu"
                            rules={[{ required: true, message: 'Chọn ngày bắt đầu' }]}
                        >
                            <DatePicker format={DATE_FORMAT} style={{ width: '100%' }} />
                        </Form.Item>
                    </Col>
                </Row>
            )}
            <Row gutter={12}>
                <Col span={12}>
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
                </Col>
                <Col span={6}>
                    <Form.Item
                        name="dateOfBirth"
                        label="Ngày sinh"
                        dependencies={['startDate']}
                        rules={[dobNotAfterStart]}
                    >
                        <DatePicker format={DATE_FORMAT} disabledDate={isFutureDate} style={{ width: '100%' }} />
                    </Form.Item>
                </Col>
                <Col span={6}>
                    <Form.Item name="gender" label="Giới tính">
                        <Select options={toOptions(GENDER)} allowClear />
                    </Form.Item>
                </Col>
            </Row>
            <Row gutter={12}>
                <Col span={12}>
                    <Form.Item
                        name="cccd"
                        label="Số CCCD / CMND"
                        rules={[{ pattern: /^(\d{9}|\d{12})$/, message: 'CCCD gồm 12 số hoặc CMND gồm 9 số' }]}
                    >
                        <Input autoComplete="off" />
                    </Form.Item>
                </Col>
                <Col span={12}>
                    <Form.Item
                        name="phone"
                        label="Số điện thoại"
                        rules={[{ pattern: /^0\d{9,10}$/, message: 'Số điện thoại không hợp lệ' }]}
                    >
                        <Input />
                    </Form.Item>
                </Col>
            </Row>
            <Form.Item
                name="relationshipToOwner"
                label="Quan hệ với chủ hộ"
                rules={[{ max: 50, message: 'Tối đa 50 ký tự' }]}
            >
                <AutoComplete options={RELATIONSHIP_OPTIONS} placeholder="VD: Chủ hộ, Vợ, Con..." />
            </Form.Item>
            {!isEdit && (
                <Form.Item name="reason" label="Ghi chú tiếp nhận" rules={[{ max: 2000, message: 'Tối đa 2000 ký tự' }]}>
                    <Input.TextArea rows={2} />
                </Form.Item>
            )}
        </FormModal>
    );
}
